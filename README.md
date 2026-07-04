# ofx-clj

A small Clojure library for parsing OFX documents into Clojure data.

## Usage

The wrapper exposes two functions to fetch the data from
an OFX file.  There is currently no functionality for
writing OFX data to a file.

Use the wrapper in the following way:

```clojure
(ns mypackage.core
  (require '[ofx-clj.core :as ofx]))

; get the entire OFX file as a map
(def data (ofx/parse "/path/to/data.ofx"))

; get all the banking messages from the map
(ofx/find-all-transactions data "banking")
```

When a banking statement includes an OFX `<BALLIST>` block, the parsed
statement map includes a `:balance-list` key:

```clojure
{:balance-list [{:name "RENDIMENTO LIQUIDO"
                 :description "RENDIMENTO LIQUIDO NO PERIODO"
                 :balance-type "NUMBER"
                 :value 7.13M}]}
```

Sample OFX files used by the test suite are available under
`test/fixtures/ofx`. They are not included in the library runtime resources.

## License

Copyright (C) 2026 Heitor Carneiro

Distributed under the Eclipse Public License, the same as Clojure.
