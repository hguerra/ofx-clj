(defproject ofx-clj "0.1"
  :description "A Clojure wrapper for the OFX4J library for parsing OFX documents."
  :dependencies [[org.clojure/clojure "1.12.5"]
                 [com.webcohesion.ofx4j/ofx4j "1.37"]]
  :profiles {:dev  {:resource-paths ["test/fixtures"]
                    :dependencies [[nubank/matcher-combinators "3.9.2"]]}
             :test {:resource-paths ["test/fixtures"]
                    :dependencies [[nubank/matcher-combinators "3.9.2"]]}}
  :plugins [[lein-cloverage "1.2.2"]])
