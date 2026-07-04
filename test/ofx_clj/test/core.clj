(ns ofx-clj.test.core
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [matcher-combinators.test :refer [match?]]
            [ofx-clj.core :as ofx])
  (:import [com.webcohesion.ofx4j.domain.data ResponseEnvelope]
           [com.webcohesion.ofx4j.domain.data.banking AccountType BankAccountDetails
            BankStatementResponse BankStatementResponseTransaction BankingResponseMessageSet]
           [com.webcohesion.ofx4j.domain.data.common BalanceInfo CorrectionAction Currency Payee
            Status Status$Severity StatusCode Transaction TransactionList TransactionType]
           [com.webcohesion.ofx4j.domain.data.creditcard CreditCardAccountDetails
            CreditCardResponseMessageSet CreditCardStatementResponse
            CreditCardStatementResponseTransaction]
           [com.webcohesion.ofx4j.domain.data.signon FinancialInstitution SignonResponse]
           [java.util Date TreeSet]))

(defn- status-code
  [code message severity]
  (reify StatusCode
    (getCode [_] code)
    (getMessage [_] message)
    (getDefaultSeverity [_] severity)))

(defn- status
  []
  (doto (Status.)
    (.setCode (status-code 0 "OK" Status$Severity/INFO))
    (.setSeverity Status$Severity/INFO)
    (.setMessage "accepted")))

(defn- balance
  [amount as-of]
  (doto (BalanceInfo.)
    (.setAmount amount)
    (.setAsOfDate (Date. as-of))))

(defn- bank-account
  []
  (doto (BankAccountDetails.)
    (.setAccountKey "bank-key")
    (.setAccountNumber "bank-account")
    (.setAccountType AccountType/CHECKING)
    (.setBankId "bank-id")
    (.setBranchId "branch-id")))

(defn- credit-account
  []
  (doto (CreditCardAccountDetails.)
    (.setAccountKey "card-key")
    (.setAccountNumber "card-account")))

(defn- payee
  []
  (doto (Payee.)
    (.setAddress1 "address-1")
    (.setAddress2 "address-2")
    (.setAddress3 "address-3")
    (.setCity "city")
    (.setCountry "country")
    (.setName "payee")
    (.setPhone "phone")
    (.setState "state")
    (.setZip "zip")))

(defn- currency
  []
  (doto (Currency.)
    (.setCode "BRL")
    (.setExchangeRate (float 1.25))))

(defn- transaction
  []
  (doto (Transaction.)
    (.setAmount 12.34)
    (.setBankAccountTo (bank-account))
    (.setCheckNumber "check")
    (.setCorrectionAction CorrectionAction/REPLACE)
    (.setCorrectionId "correction")
    (.setCreditCardAccountTo (credit-account))
    (.setCurrency (currency))
    (.setDateAvailable (Date. 3000))
    (.setDateInitiated (Date. 2000))
    (.setDatePosted (Date. 1000))
    (.setId "transaction-id")
    (.setMemo "memo")
    (.setName "name")
    (.setOriginalCurrency (currency))
    (.setPayee (payee))
    (.setPayeeId "payee-id")
    (.setReferenceNumber "reference")
    (.setStandardIndustrialCode "sic")
    (.setTempId "temp-id")
    (.setTransactionType TransactionType/CREDIT)))

(defn- transaction-list
  []
  (doto (TransactionList.)
    (.setStart (Date. 1000))
    (.setEnd (Date. 2000))
    (.setTransactions [(transaction)])))

(defn- bank-response
  []
  (doto (BankStatementResponse.)
    (.setAccount (bank-account))
    (.setAvailableBalance (balance 20.0 3000))
    (.setCurrencyCode "BRL")
    (.setLedgerBalance (balance 10.0 2000))
    (.setMarketingInfo "marketing")
    (.setTransactionList (transaction-list))))

(defn- bank-response-transaction
  []
  (doto (BankStatementResponseTransaction.)
    (.setMessage (bank-response))))

(defn- credit-response
  []
  (doto (CreditCardStatementResponse.)
    (.setAccount (credit-account))
    (.setAvailableBalance (balance 20.0 3000))
    (.setCurrencyCode "BRL")
    (.setLedgerBalance (balance 10.0 2000))
    (.setMarketingInfo "marketing")
    (.setTransactionList (transaction-list))))

(defn- credit-response-transaction
  []
  (doto (CreditCardStatementResponseTransaction.)
    (.setMessage (credit-response))))

(defn- signon-response
  []
  (let [institution (doto (FinancialInstitution.)
                      (.setId "institution-id")
                      (.setOrganization "institution"))]
    (doto (SignonResponse.)
      (.setAccessKey "access-key")
      (.setAccountLastUpdated (Date. 1000))
      (.setFinancialInstitution institution)
      (.setLanguage "POR")
      (.setProfileLastUpdated (Date. 2000))
      (.setSessionId "session-id")
      (.setStatus (status))
      (.setTimestamp (Date. 3000))
      (.setUserKey "user-key")
      (.setUserKeyExpiration (Date. 4000)))))

(defn- banking-message-set
  []
  (doto (BankingResponseMessageSet.)
    (.setVersion "1")
    (.setStatementResponse (bank-response-transaction))))

(defn- credit-message-set
  []
  (doto (CreditCardResponseMessageSet.)
    (.setVersion "1")
    (.setStatementResponse (credit-response-transaction))))

(defn- envelope
  []
  (doto (ResponseEnvelope.)
    (.setMessageSets (doto (TreeSet.)
                       (.add (banking-message-set))
                       (.add (credit-message-set))))))

(defn- fixture-text
  [fixture]
  (slurp (io/resource fixture)))

(defn- fixture
  [fixture]
  (io/resource fixture))

(deftest parse-data-converts-common-ofx4j-values
  (testing "GIVEN primitive OFX4J domain values, SHOULD return plain Clojure data"
    (is (match? 1234 (ofx/parse-data (Date. 1234))))
    (is (match? {:code "BRL" :exchange-rate 1.25} (ofx/parse-data (currency))))
    (is (match? {:id "institution-id" :organization "institution"}
                (ofx/parse-data (doto (FinancialInstitution.)
                                  (.setId "institution-id")
                                  (.setOrganization "institution")))))
    (is (match? {:code 0 :default-severity "INFO" :message "OK"}
                (ofx/parse-data (status-code 0 "OK" Status$Severity/INFO))))
    (is (match? {:code {:code 0 :default-severity "INFO" :message "OK"}
                 :severity "INFO"
                 :message "accepted"}
                (ofx/parse-data (status))))
    (is (match? {:amount 12.5M :as-of-date 5000}
                (ofx/parse-data (balance 12.5 5000))))))

(deftest parse-data-converts-account-payee-and-transaction-values
  (testing "GIVEN account and payee objects, SHOULD preserve supported fields"
    (is (match? {:account-key "card-key" :account-number "card-account"}
                (ofx/parse-data (credit-account))))
    (is (match? {:account-key "bank-key"
                 :account-number "bank-account"
                 :account-type "CHECKING"
                 :bank-id "bank-id"
                 :branch-id "branch-id"}
                (ofx/parse-data (bank-account))))
    (is (match? {:address1 "address-1"
                 :address2 "address-2"
                 :address3 "address-3"
                 :city "city"
                 :country "country"
                 :name "payee"
                 :phone "phone"
                 :state "state"
                 :zip "zip"}
                (ofx/parse-data (payee)))))

  (testing "GIVEN transactions and transaction lists, SHOULD recursively convert nested data"
    (is (match? {:amount 12.34M
                 :bank-account-to {:account-number "bank-account"}
                 :check-number "check"
                 :correction-action "REPLACE"
                 :correction-id "correction"
                 :creditcard-account-to {:account-number "card-account"}
                 :currency {:code "BRL"}
                 :date-available 3000
                 :date-initiated 2000
                 :date-posted 1000
                 :id "transaction-id"
                 :memo "memo"
                 :name "name"
                 :original-currency {:code "BRL"}
                 :payee {:name "payee"}
                 :payee-id "payee-id"
                 :reference-number "reference"
                 :standard-industrial-code "sic"
                 :temp-id "temp-id"
                 :transaction-type "CREDIT"}
                (ofx/parse-data (transaction))))
    (is (nil? (:amount (ofx/parse-data (Transaction.)))))
    (is (match? {:start 1000
                 :end 2000
                 :transactions [{:id "transaction-id"}]}
                (update (ofx/parse-data (transaction-list)) :transactions doall)))))

(deftest parse-data-converts-responses-and-message-sets
  (testing "GIVEN statement responses, SHOULD convert banking and creditcard shapes"
    (is (match? {:account {:account-number "bank-account"}
                 :available-balance {:amount 20.0M}
                 :currency-code "BRL"
                 :ledger-balance {:amount 10.0M}
                 :marketing-info "marketing"
                 :response-message-name "bank statement"
                 :transaction-list {:transactions [{:id "transaction-id"}]}}
                (update-in (ofx/parse-data (bank-response))
                           [:transaction-list :transactions]
                           doall)))
    (is (match? {:message {:account {:account-number "bank-account"}}
                 :wrapped-message {:account {:account-number "bank-account"}}}
                (ofx/parse-data (bank-response-transaction))))
    (is (match? {:account {:account-number "card-account"}
                 :available-balance {:amount 20.0M}
                 :currency-code "BRL"
                 :ledger-balance {:amount 10.0M}
                 :marketing-info "marketing"
                 :response-message-name "credit card statement"
                 :transaction-list {:transactions [{:id "transaction-id"}]}}
                (update-in (ofx/parse-data (credit-response))
                           [:transaction-list :transactions]
                           doall)))
    (is (match? {:message {:account {:account-number "card-account"}}
                 :wrapped-message {:account {:account-number "card-account"}}}
                (ofx/parse-data (credit-response-transaction)))))

  (testing "GIVEN signon and message sets, SHOULD include type, version, and messages"
    (is (match? {:access-key "access-key"
                 :account-last-updated #inst "1970-01-01T00:00:01.000-00:00"
                 :financial-institution {:id "institution-id"}
                 :language "POR"
                 :profile-last-updated #inst "1970-01-01T00:00:02.000-00:00"
                 :response-message-name "signon"
                 :session-id "session-id"
                 :status {:severity "INFO"}
                 :status-holder-name "signon"
                 :timestamp #inst "1970-01-01T00:00:03.000-00:00"
                 :user-key "user-key"
                 :user-key-expiration #inst "1970-01-01T00:00:04.000-00:00"}
                (ofx/parse-data (signon-response))))
    (is (match? {:type "banking" :version "1" :messages [{:message {:currency-code "BRL"}}]}
                (update (ofx/parse-data (banking-message-set)) :messages doall)))
    (is (match? {:type "creditcard" :version "1" :messages [{:message {:currency-code "BRL"}}]}
                (update (ofx/parse-data (credit-message-set)) :messages doall)))
    (is (match? [{:type "banking"} {:type "creditcard"}]
                (doall (ofx/parse-data (envelope)))))))

(deftest parse-data-handles-nil-and-unknown-values
  (testing "GIVEN nil or unsupported values, SHOULD return nil or a diagnostic class map"
    (is (nil? (ofx/parse-data nil)))
    (is (match? {:class "----- class java.lang.String -----"}
                (ofx/parse-data "unsupported")))))

(deftest readme-example-with-sample-files
  (testing "GIVEN bundled sample banking files, SHOULD parse and query like the README example"
    (let [sample-data (doall (ofx/parse (fixture "ofx/sample.ofx")))
          sample-txs  (doall (ofx/find-all-transactions sample-data "banking"))
          sample2-data (doall (ofx/parse (fixture "ofx/sample2.ofx")))
          sample2-txs  (doall (ofx/find-all-transactions sample2-data "banking"))]
      (is (match? [{:type "signon"} {:type "banking"}] sample-data))
      (is (match? [{:name "DEPOSIT"} {:name "TRANSFER"} {:name "John Hancock"}] sample-txs))
      (is (match? [{:type "signon"} {:type "banking"}] sample2-data))
      (is (match? [{:name "GROCER A & Z"} {:name "DEPOSIT    000000"}] sample2-txs)))))

(deftest parse-string-parses-ofx-content
  (testing "GIVEN OFX text, SHOULD parse from a StringReader"
    (let [data (doall (ofx/parse-string (fixture-text "ofx/sample.ofx")))]
      (is (match? [{:type "signon"} {:type "banking"}] data))))

  (testing "GIVEN a BALLIST record with optional tags missing, SHOULD preserve nil fields"
    (let [data (doall (ofx/parse-string
                       (str/replace (fixture-text "ofx/savings-accounts.ofx")
                                    #"<DESC>Fixture description</DESC>"
                                    "")))
          statement (-> data second :messages first :message)]
      (is (match? [{:name "Fixture name"
                    :description nil
                    :balance-type "NUMBER"
                    :value 1.00M}]
                  (:balance-list statement))))))

(deftest real-world-fixtures-are-anonymized-and-parseable
  (testing "GIVEN anonymized credit card fixture, SHOULD parse creditcard transactions"
    (let [content (fixture-text "ofx/credit-card.ofx")
          data    (doall (ofx/parse (fixture "ofx/credit-card.ofx")))
          txs     (doall (ofx/find-all-transactions data "creditcard"))]
      (is (not (re-find #"\d{3}\.\d{3}\.\d{3}-\d{2}|\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}" content)))
      (is (not (re-find #"(?i)heitor|carneiro|cpf|cnpj|ag[eê]ncia|conta|pix|nubank|nu pagamentos" content)))
      (is (match? [{:type "signon"} {:type "creditcard"}] data))
      (is (= 52 (count txs)))
      (is (every? #(= "Fixture transaction" (:memo %)) txs))))

  (testing "GIVEN anonymized savings fixture, SHOULD parse banking transactions"
    (let [content (fixture-text "ofx/savings-accounts.ofx")
          data    (doall (ofx/parse (fixture "ofx/savings-accounts.ofx")))
          statement (-> data second :messages first :message)
          txs     (doall (ofx/find-all-transactions data "banking"))]
      (is (not (re-find #"\d{3}\.\d{3}\.\d{3}-\d{2}|\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}" content)))
      (is (not (re-find #"(?i)heitor|carneiro|cpf|cnpj|ag[eê]ncia|conta|pix|nubank|nu pagamentos" content)))
      (is (match? [{:type "signon"} {:type "banking"}] data))
      (is (match? [{:name "Fixture name"
                    :description "Fixture description"
                    :balance-type "NUMBER"
                    :value 1.00M}]
                  (:balance-list statement)))
      (is (= 27 (count txs)))
      (is (every? #(= "Fixture transaction" (:memo %)) txs)))))
