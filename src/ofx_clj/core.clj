(ns ofx-clj.core
  (:require [clojure.data.xml :as xml]
            [clojure.string :as str]))

(defn- read-source
  [source]
  (slurp source))

(defn- ofx-body
  [source]
  (if-let [idx (str/index-of source "<OFX>")]
    (subs source idx)
    source))

(defn- escape-bare-ampersands
  [source]
  (str/replace source #"&(?!(?:#\d+|#x[0-9A-Fa-f]+|[A-Za-z][A-Za-z0-9]+);)" "&amp;"))

(defn- close-sgml-scalar-tags
  [source]
  (->> (str/split-lines source)
       (map (fn [line]
              (if (str/includes? line "</")
                line
                (str/replace line #"^(\s*)<([A-Z0-9]+)>([^<]*\S[^<]*)(\s*)$"
                             (fn [[_ indent tag value suffix]]
                               (str indent "<" tag ">" value "</" tag ">" suffix))))))
       (str/join "\n")))

(defn- normalize-ofx
  [source]
  (-> source
      ofx-body
      close-sgml-scalar-tags
      escape-bare-ampersands))

(defn- parse-xml
  [source]
  (xml/parse-str (normalize-ofx source)))

(defn- elements
  [node]
  (filter map? (:content node)))

(defn- children
  [node tag]
  (filter #(= tag (:tag %)) (elements node)))

(defn- child
  [node tag]
  (first (children node tag)))

(defn- text
  [node]
  (some->> (:content node)
           (filter string?)
           (apply str)
           str/trim
           not-empty))

(defn- child-text
  [node tag]
  (some-> node (child tag) text))

(defn- parse-amount
  [amount]
  (when (seq amount)
    (bigdec amount)))

(defn- parse-long-or-nil
  [value]
  (when (seq value)
    (parse-long value)))

(defn- parse-time-zone
  [zone]
  (cond
    (str/blank? zone) "GMT"
    (re-matches #"[+-]?\d+(:[A-Za-z]+)?" zone)
    (let [[_ sign hours] (re-matches #"([+-]?)(\d+).*" zone)
          sign (if (= "-" sign) "-" "+")]
      (format "GMT%s%02d:00" sign (parse-long hours)))
    :else "GMT"))

(defn- parse-date
  [value]
  (when (seq value)
    (let [[_ date time _ zone] (re-matches #"(\d{8})(\d{0,6})(?:\.(\d+))?(?:\[([^\]]+)\])?.*" value)
          time (str (subs (str time "000000") 0 6))
          parser (java.text.SimpleDateFormat. "yyyyMMddHHmmss")]
      (.setTimeZone parser (java.util.TimeZone/getTimeZone (parse-time-zone zone)))
      (.getTime (.parse parser (str date time))))))

(defn- status-code
  [status]
  {:code (parse-long-or-nil (child-text status :CODE))})

(defn- status
  [status]
  {:code (status-code status)
   :severity (child-text status :SEVERITY)
   :message (child-text status :MESSAGE)})

(defn- financial-institution
  [fi]
  {:id (child-text fi :FID)
   :organization (child-text fi :ORG)})

(defn- signon-response
  [sonrs]
  {:access-key (child-text sonrs :ACCESSKEY)
   :account-last-updated (parse-date (child-text sonrs :DTACCTUP))
   :financial-institution (some-> sonrs (child :FI) financial-institution)
   :language (child-text sonrs :LANGUAGE)
   :profile-last-updated (parse-date (child-text sonrs :DTPROFUP))
   :response-message-name "signon"
   :session-id (child-text sonrs :SESSCOOKIE)
   :status (some-> sonrs (child :STATUS) status)
   :status-holder-name "signon"
   :timestamp (parse-date (child-text sonrs :DTSERVER))
   :user-key (child-text sonrs :USERKEY)
   :user-key-expiration (parse-date (child-text sonrs :TSKEYEXPIRE))})

(defn- balance-info
  [balance]
  (when balance
    {:amount (parse-amount (child-text balance :BALAMT))
     :as-of-date (parse-date (child-text balance :DTASOF))}))

(defn- bank-account
  [account]
  {:account-key nil
   :account-number (child-text account :ACCTID)
   :account-type (child-text account :ACCTTYPE)
   :bank-id (child-text account :BANKID)
   :branch-id (child-text account :BRANCHID)})

(defn- credit-card-account
  [account]
  {:account-key nil
   :account-number (child-text account :ACCTID)})

(defn- balance-record
  [balance]
  {:name (child-text balance :NAME)
   :description (child-text balance :DESC)
   :balance-type (child-text balance :BALTYPE)
   :value (parse-amount (child-text balance :VALUE))})

(defn- balance-list
  [statement]
  (when-let [balance-list (child statement :BALLIST)]
    (not-empty (mapv balance-record (children balance-list :BAL)))))

(defn- transaction
  [transaction]
  {:amount (parse-amount (child-text transaction :TRNAMT))
   :bank-account-to (some-> transaction (child :BANKACCTTO) bank-account)
   :check-number (child-text transaction :CHECKNUM)
   :correction-action (child-text transaction :CORRECTACTION)
   :correction-id (child-text transaction :CORRECTFITID)
   :creditcard-account-to (some-> transaction (child :CCACCTTO) credit-card-account)
   :currency nil
   :date-available (parse-date (child-text transaction :DTAVAIL))
   :date-initiated (parse-date (child-text transaction :DTUSER))
   :date-posted (parse-date (child-text transaction :DTPOSTED))
   :id (child-text transaction :FITID)
   :memo (child-text transaction :MEMO)
   :name (child-text transaction :NAME)
   :original-currency nil
   :payee nil
   :payee-id (child-text transaction :PAYEEID)
   :reference-number (child-text transaction :REFNUM)
   :standard-industrial-code (child-text transaction :SIC)
   :temp-id (child-text transaction :TRNTMPID)
   :transaction-type (child-text transaction :TRNTYPE)})

(defn- transaction-list
  [statement]
  (when-let [transaction-list (child statement :BANKTRANLIST)]
    {:end (parse-date (child-text transaction-list :DTEND))
     :start (parse-date (child-text transaction-list :DTSTART))
     :transactions (mapv transaction (children transaction-list :STMTTRN))}))

(defn- statement-response
  [statement account-fn response-message-name]
  (let [account (or (child statement :BANKACCTFROM)
                    (child statement :CCACCTFROM))]
    {:account (some-> account account-fn)
     :available-balance (balance-info (child statement :AVAILBAL))
     :balance-list (balance-list statement)
     :currency-code (child-text statement :CURDEF)
     :ledger-balance (balance-info (child statement :LEDGERBAL))
     :marketing-info (child-text statement :MKTGINFO)
     :response-message-name response-message-name
     :transaction-list (transaction-list statement)}))

(defn- response-transaction
  [transaction statement-tag account-fn response-message-name]
  (let [message (some-> transaction
                        (child statement-tag)
                        (statement-response account-fn response-message-name))]
    {:message message
     :wrapped-message message}))

(defn- signon-message-set
  [ofx]
  (when-let [message-set (child ofx :SIGNONMSGSRSV1)]
    {:type "signon"
     :version "1"
     :messages (mapv signon-response (children message-set :SONRS))}))

(defn- banking-message-set
  [ofx]
  (when-let [message-set (child ofx :BANKMSGSRSV1)]
    {:type "banking"
     :version "1"
     :messages (mapv #(response-transaction % :STMTRS bank-account "bank statement")
                     (children message-set :STMTTRNRS))}))

(defn- credit-card-message-set
  [ofx]
  (when-let [message-set (child ofx :CREDITCARDMSGSRSV1)]
    {:type "creditcard"
     :version "1"
     :messages (mapv #(response-transaction % :CCSTMTRS credit-card-account "credit card statement")
                     (children message-set :CCSTMTTRNRS))}))

(defn parse-string
  [source]
  (let [ofx (parse-xml source)]
    (into [] (keep identity) [(signon-message-set ofx)
                              (banking-message-set ofx)
                              (credit-card-message-set ofx)])))

(defn parse
  "Parse the given OFX file."
  [source]
  (parse-string (read-source source)))

(defn- find-message-set
  "Find messages relating to the given type from a map returned by parse."
  [data type]
  (filter #(= (:type %) type) data))

(defn- find-responses
  "Find responses in the given message set."
  [message-set]
  (mapcat :messages message-set))

(defn- find-messages
  "Find all the messages in the given list of responses."
  [responses]
  (map :message responses))

(defn- find-transactions
  "Find all the transactions in a given list of messages."
  [messages]
  (mapcat (comp :transactions :transaction-list) messages))

(defn find-all-transactions
  "Find all the transactions of a certain type in a map returned by parse.

  For example,
  (find-all-transactions (parse \"/path/to/file\") \"banking\".)"
  [data type]
  (find-transactions (find-messages (find-responses (find-message-set data type)))))
