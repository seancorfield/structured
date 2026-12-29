# structured [![Clojure CI Release](https://github.com/seancorfield/structured/actions/workflows/test-and-release.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test-and-release.yml) [![Clojure CI Develop](https://github.com/seancorfield/structured/actions/workflows/test-and-snapshot.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test-and-snapshot.yml) [![Clojure CI Pull Request](https://github.com/seancorfield/structured/actions/workflows/test.yml/badge.svg)](https://github.com/seancorfield/structured/actions/workflows/test.yml)

A Clojure wrapper for Java's structured concurrency.

> [My AI Usage Statement](https://corfield.org/blog/2026/08/02/ai/)

## Installation

For `deps.edn` under `:deps`:

```clojure
com.github.seancorfield/structured {:mvn/version "0.0.2"}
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

The default "join" behavior is to wait for all forked tasks to complete, and
throw an exception if any of the tasks fail.

`task/join` can return other values if you open the scope with a non-default
"join" behavior. Those are available through the `task/joiner` function, which
can be passed a joiner policy, and an optional exception wrapping function
(see below for that).

* `(task/joiner scope :await)` - waits for all tasks to complete successfully, throws on any task faiure (and cancels the remaining tasks), `task/join` will return `nil` (essentially the default behavior of `task/open` without a joiner),
* `(task/joiner scope :all)` - waits for all tasks to complete successfully, throws on any task failure (and cancels the remaining tasks), `task/join` will return a collection of all the task results,
* `(task/joiner scope :any)` - waits for any one task to complete successfully, then cancels the remaining tasks, `task/join` will return the result of the first task to complete successfully, throws if no task succeeds,
* `(task/joiner scope :until pred)` - waits for tasks to complete until the predicate `pred` returns `true` for a task's state and/or result, then cancels the remaining tasks, `task/join` returns a collection of all the tasks, the states of those tasks may be `:failed`, `:success`, or `:unavailable` (use `task/state` to check each task), `pred` is passed a completed task and should use `task/state` to check for `:success` (and maybe call `task/result`) or `:failed` (and maybe call `task/exception`),
* `(task/joiner scope :collect)` - waits for all tasks to complete, `task/join` returns a collection of all the tasks, equivalent to `(task/joiner :until (constantly false))`.

The joiner returned by `task/joiner` should be passed as the first argument 
to `task/open`:

```clojure
(with-scope [scope (task/open (task/joiner scope :all))]
  (task/fork scope #(do-something))
  (task/fork scope #(do-something-else))
  ;; ...
  (let [results (task/join scope)]
    ;; results is a vector of all the task results
    (println "Results:" results)))
```

```clojure
(with-scope [scope (task/open (task/joiner scope :collect))]
  (task/fork scope #(do-something))
  (task/fork scope #(do-something-else))
  ;; ...
  (let [{:keys [failed success]} (group-by task/state (task/join scope))]
    (println (count failed) "tasks failed,")
    (println (count success) "tasks succeeded.")))
```

To summarize, the result of `task/join` depends on the joiner policy for the scope:
* `:await` - `nil`, throws on any task failure
* `:all` - `[<result> ...]`, a collection of all task results, throws on any task failure
* `:any` - `<result>`, a single task results, throws if no task succeeds
* `:until` - `[<task> ...]`, a collection of all tasks, does not throw
* `:collect` - `[<task> ...]`, a collection of all tasks, does not throw

The state of a task (from `task/state`) returned by `task/join` for those last two policies may be:
* `:failed` - the task failed, use `task/exception` to get the exception,
* `:success` - the task succeeded, use `task/result` to get the result,
* `:unavailable` - the task was canceled before it completed.

### Forking Multiple Tasks

To make it more convenient to fork multiple tasks, `structured` provides
two functions: `task/fork-all` and `task/fork-map`.

* `(task/fork-all scope coll)` - given a collection of tasks (functions), forks each task in order,
* `(task/fork-all scope f1 f2 ...)` - given multiple tasks (functions), forks each task in order,
* `(task/fork-map scope f coll)` - given a function and a collection, forks a task for each element in the collection, applying the function to it.

```clojure
(with-scope [scope (task/open (task/joiner scope :all))]
  (task/fork-map scope calculate [1 2 3])
  (let [results (task/join scope)]
    ;; results is [(calculate 1) (calculate 2) (calculate 3)]:
    (println "Results:" results)))
```

### Wrapping Exceptions

As noted above, in cases where `task/join` will throw on task failure, the
task's exception is wrapped in `ExecutionException`. For the `:all`, `:any`,
and `:await` joiner policies, you can provide an exception wrapping function,
that will be applied to the task's exception and should return a new exception
with the task's exception as its argument.

You might want to wrap task failure exceptions with `ex-info` to provide
more context about the failure:

```clojure
(with-scope [scope 
             (task/open 
              (task/joiner :all #(ex-info "Task failed" {:some data} %)))]
  (task/fork scope #(do-something))
  ;; ...
  (task/join scope))
```

If `do-something` (or any other forked task) throws an exception, `task/join`
will now throw a `clojure.lang.ExceptionInfo` with the original exception as
the cause.

### Scope Configuration

A scope's configuration can be modified to give the scope a name, set a timeout
for forked tasks, and/or provide a different thread factory (than the default
of a virtual thread factory with unnamed threads).

A scope can be modified when it is opened by passing in a `UnaryOperator`, which
is applied to the (default) configuration, which returns an updated configuration.

Three operator-returning functions are provided:
* `task/op-with-name` - sets the scope name,
* `task/op-with-timeout` - sets the timeout for forked tasks,
* `task/op-with-thread-factory` - sets the thread factory for forked tasks.

For convenience, `task/op-with-named-thread-factory` creates a thread factory
that names threads using the given prefix followed by a sequence number.

```clojure
(with-scope [scope (task/open (task/op-with-timeout (Duration/ofSeconds 5)))]
  (task/fork scope #(i-might-be-slow))
  (task/join scope) ; throws if the task exceeds the timeout
  ;; ...
  )
```


## License

Copyright © 2026 Sean Corfield

Distributed under the [Eclipse Public License 2.0](https://www.eclipse.org/legal/epl-2.0)
