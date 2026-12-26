# org.corfield/structured

A Clojure wrapper for Java's structured concurrency.

> [My AI Usage Statement](https://corfield.org/blog/2026/08/02/ai/)

## Usage

For `deps.edn` under `:deps`:

```clojure
org.corfield/structured {:mvn/version "0.1.0"}
```

To use:

```clojure
(:require [org.corfield.structured :as task :refer [with-scope]])
```

The simplest usage pattern is to open a task scope, fork tasks within it,
and then join the scope to wait for all tasks to complete:

```clojure
(with-scope [scope (task/open)]
  (task/fork scope #(do-something))
  ;; ...
  (task/join scope))
```

You can capture the tasks returned by `task/fork` and check their state and get
their result:

```clojure
(with-scope [scope (task/open)]
  (let [task1 (task/fork scope #(do-something))]
    ;; ...
    (task/join scope)
    ;; all tasks succeeded:
    (println "Task state:" (task/state task1)) ; :success
    (println "Task produced:" (task/result task1))))
```

> Note: requires Java 27 or later for `java.util.concurrent.StructuredTaskScope` and related classes.

> Note: requires Clojure 1.12 or later (for qualified method interop calls).

## License

Copyright © 2026 Sean Corfield

Distributed under the [Eclipse Public License 2.0](https://www.eclipse.org/legal/epl-2.0)
