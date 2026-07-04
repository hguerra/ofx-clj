(ns ofx-clj.test.core
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [matcher-combinators.test :refer [match?]]
            [ofx-clj.core :as ofx]))

(defn- fixture
  [path]
  (io/resource path))

(defn- fixture-text
  [path]
  (slurp (fixture path)))

(defn- parse-fixture
  [path]
  (doall (ofx/parse (fixture path))))

(defn- transactions
  [data type]
  (doall (ofx/find-all-transactions data type)))

(def pii-pattern
  #"\d{3}\.\d{3}\.\d{3}-\d{2}|\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}|(?i)heitor|carneiro|cpf|cnpj|ag[eê]ncia|conta|pix|nubank|nu pagamentos")

(deftest readme-example-with-sgml-sample-files
  (testing "GIVEN bundled OFX v1/SGML samples, SHOULD parse and query like the README example"
    (let [sample-data (parse-fixture "ofx/sample.ofx")
          sample-txs  (transactions sample-data "banking")
          sample2-data (parse-fixture "ofx/sample2.ofx")
          sample2-txs  (transactions sample2-data "banking")]
      (is (match? [{:type "signon"} {:type "banking"}] sample-data))
      (is (match? [{:name "DEPOSIT"} {:name "TRANSFER"} {:name "John Hancock"}] sample-txs))
      (is (match? [{:type "signon"} {:type "banking"}] sample2-data))
      (is (match? [{:name "GROCER A & Z"} {:name "DEPOSIT    000000"}] sample2-txs)))))

(deftest parse-string-normalizes-ofx-content
  (testing "GIVEN OFX text with headers and SGML scalar tags, SHOULD parse from a string"
    (let [data (doall (ofx/parse-string (fixture-text "ofx/sample.ofx")))]
      (is (match? [{:type "signon"} {:type "banking"}] data))))

  (testing "GIVEN an unescaped ampersand in a scalar value, SHOULD escape it before XML parsing"
    (let [data (doall (ofx/parse-string (fixture-text "ofx/sample2.ofx")))
          txs  (transactions data "banking")]
      (is (match? [{:name "GROCER A & Z"} {:name "DEPOSIT    000000"}] txs))))

  (testing "GIVEN XML without an OFX root, SHOULD return no message sets"
    (is (= [] (ofx/parse-string "<ROOT/>")))))

(deftest anonymized-real-world-fixtures-are-parseable
  (testing "GIVEN anonymized credit card fixture, SHOULD parse creditcard transactions"
    (let [content (fixture-text "ofx/credit-card-statement.ofx")
          data    (parse-fixture "ofx/credit-card-statement.ofx")
          txs     (transactions data "creditcard")
          statement (-> data second :messages first :message)]
      (is (not (re-find pii-pattern content)))
      (is (match? [{:type "signon"} {:type "creditcard"}] data))
      (is (match? {:account {:account-number "FIXTURE-ACCOUNT"}
                   :available-balance nil
                   :balance-list nil
                   :currency-code "BRL"
                   :ledger-balance {:amount 100.00M}
                   :response-message-name "credit card statement"
                   :transaction-list {:transactions sequential?}}
                  statement))
      (is (= 52 (count txs)))
      (is (every? #(= "Fixture transaction" (:memo %)) txs))))

  (testing "GIVEN anonymized bank statement fixture, SHOULD parse banking transactions and BALLIST"
    (let [content (fixture-text "ofx/bank-statement.ofx")
          data    (parse-fixture "ofx/bank-statement.ofx")
          statement (-> data second :messages first :message)
          txs     (transactions data "banking")]
      (is (not (re-find pii-pattern content)))
      (is (match? [{:type "signon"} {:type "banking"}] data))
      (is (match? {:account {:account-number "FIXTURE-ACCOUNT"
                             :account-type "CHECKING"
                             :bank-id "0000"
                             :branch-id "0000"}
                   :balance-list [{:name "Fixture name"
                                   :description "Fixture description"
                                   :balance-type "NUMBER"
                                   :value 1.00M}]
                   :currency-code "BRL"
                   :ledger-balance {:amount 100.00M}}
                  statement))
      (is (= 27 (count txs)))
      (is (every? #(= "Fixture transaction" (:memo %)) txs)))))

(deftest optional-fields-remain-nil
  (testing "GIVEN optional BALLIST tags missing, SHOULD preserve nil fields"
    (let [data (doall (ofx/parse-string
                       (str/replace (fixture-text "ofx/bank-statement.ofx")
                                    #"<DESC>Fixture description</DESC>"
                                    "")))
          statement (-> data second :messages first :message)]
      (is (match? [{:name "Fixture name"
                    :description nil
                    :balance-type "NUMBER"
                    :value 1.00M}]
                  (:balance-list statement)))))

  (testing "GIVEN optional account and transaction fields missing, SHOULD expose nil values"
    (let [tx (-> (parse-fixture "ofx/credit-card-statement.ofx")
                 (transactions "creditcard")
                 first)]
      (is (match? {:bank-account-to nil
                   :check-number nil
                   :correction-action nil
                   :creditcard-account-to nil
                   :currency nil
                   :date-available nil
                   :date-initiated nil
                   :original-currency nil
                   :payee nil}
                  tx)))))

(deftest original-pii-files-parse-without-copying-sensitive-data
  (testing "GIVEN original local credit card OFX, SHOULD validate shape without exposing content"
    (let [data (doall (ofx/parse "tmp/credit-card.ofx"))
          txs  (transactions data "creditcard")]
      (is (match? [{:type "signon"} {:type "creditcard"}] data))
      (is (= 52 (count txs)))))

  (testing "GIVEN original local bank statement OFX, SHOULD validate shape without exposing content"
    (let [data (doall (ofx/parse "tmp/savings-accounts.ofx"))
          statement (-> data second :messages first :message)
          txs  (transactions data "banking")]
      (is (match? [{:type "signon"} {:type "banking"}] data))
      (is (= 27 (count txs)))
      (is (= 1 (count (:balance-list statement)))))))
