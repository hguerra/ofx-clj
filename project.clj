(defproject ofx-clj "0.1"
  :description "A small Clojure library for parsing OFX documents into Clojure data."
  :dependencies [[org.clojure/clojure "1.12.5"]
                 [org.clojure/data.xml "0.2.0-alpha11"]]
  :profiles {:dev  {:resource-paths ["test/fixtures"]
                    :dependencies [[nubank/matcher-combinators "3.9.2"]]}
             :test {:resource-paths ["test/fixtures"]
                    :dependencies [[nubank/matcher-combinators "3.9.2"]]}}
  :plugins [[lein-cloverage "1.2.2"]])
