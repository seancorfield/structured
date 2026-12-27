# org.corfield/structured [![Clojure CI Release](https://github.com/seancorfield/structured/actions/workflows/test-and-release.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test-and-release.yml) [![Clojure CI Develop](https://github.com/seancorfield/structured/actions/workflows/test-and-snapshot.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test-and-snapshot.yml) [![Clojure CI Pull Request](https://github.com/seancorfield/structured/actions/workflows/test.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test.yml)

A Clojure wrapper for Java's structured concurrency.

> [My AI Usage Statement](https://corfield.org/blog/2026/08/02/ai/)

## Installation

For `deps.edn` under `:deps`:

```clojure
org.corfield/structured {:mvn/version "0.0.1-SNAPSHOT"}
```

To use:

```clojure
(:require [org.corfield.structured :as task :refer [with-scope]])
```

> Note: requires Java 27 or later for `java.util.concurrent.StructuredTaskScope` and related classes.

Currently tested against: Temurin 27, OpenJDK 28-ea, OpenJDK 29-ea.

> Note: requires Clojure 1.12 or later (for qualified method interop calls).

Currently tested against: Clojure 1.12.8, Clojure 1.13.0-alpha12.

### Java Documentation

See [Structured Concurrency](https://docs.oracle.com/en/java/javase/27/core/structured-concurrency.html)
for Oracle's overview of this feature in Java 27, and the
[Reference Documentation for `StructuredTaskScope`](https://docs.oracle.com/en/java/javase/27/docs/api/java.base/java/util/concurrent/StructuredTaskScope.html) etc.

### Basic Usage 

The simplest usage pattern is to open a task scope, fork tasks within it,
and then join the scope to wait for all tasks to complete:

```clojure
(with-scope [scope (task/open)]
  (task/fork scope #(do-something))
  ;; ...
  (task/join scope))
```

The default behavior here is that `task/join` will wait for all the forked
tasks to complete (and return `nil`). If any task fails (throws an exception),
then `task/join` will throw an `ExecutionException`, with the task's exception
as its cause. That means you could `try`/`catch` around `task/join` and call
`ex-cause` to get the task's exception.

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

Since `task/join` throws if any task fails, after that call, all tasks in the
scope have completed successfully and you can get their results.

### Joiners

### Mapping Exceptions

### Scope Configuration

## License

Copyright © 2026 Sean Corfield

Distributed under the [Eclipse Public License 2.0](https://www.eclipse.org/legal/epl-2.0)
