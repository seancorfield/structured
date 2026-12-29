;; copyright (c) 2026 Sean Corfield, all rights reserved.

(ns org.corfield.structured
  "Convenience functions and macros for working with `StructuredTaskScope`."
  (:require [clojure.string :as str])
  (:import (java.time Duration)
           (java.util.concurrent
            StructuredTaskScope
            StructuredTaskScope$Configuration
            StructuredTaskScope$Joiner
            StructuredTaskScope$Subtask
            ThreadFactory)
           (java.util.function Function Predicate UnaryOperator)))

(set! *warn-on-reflection* true)

;; StructuredTaskScope

(defn open
  "`(StructuredTaskScope/open ...)`
   
   With no arguments, opens a default scope.
   With a single `Joiner` argument, opens a default scope with that joiner.
   With a single function argument, opens a scope with that function applied to
   the scope configuration.
   With two arguments -- a `Joiner` and a function -- opens a scope with that 
   joiner, and the function applied to the scope configuration."
  (^StructuredTaskScope
   []
   (StructuredTaskScope/open))
  (^StructuredTaskScope
   [joiner-or-fn]
   (if (instance? StructuredTaskScope$Joiner joiner-or-fn)
     (StructuredTaskScope/open ^StructuredTaskScope$Joiner joiner-or-fn)
     (StructuredTaskScope/open ^UnaryOperator joiner-or-fn)))
  (^StructuredTaskScope
   [^StructuredTaskScope$Joiner joiner ^UnaryOperator fn]
   (StructuredTaskScope/open joiner fn)))

(defn join
  "`(.join scope)`
   
   Provided for completeness, just to avoid bare interop and type hints.
   
   Depending on the `Joiner` used, may return `nil`, a single result, or
   a collection of results."
  [^StructuredTaskScope scope]
  (StructuredTaskScope/.join scope))

(defn fork
  "`(.fork scope ^Callable f)`
   
   Forks a new `Subtask` for the function `f` within the given scope.

   Returns a `Subtask`.
   
   We assume all forked functions are `Callable` since every Clojure function
   returns _something_, even if it is `nil`."
  ^StructuredTaskScope$Subtask
  [^StructuredTaskScope scope f]
  (StructuredTaskScope/.fork scope ^Callable f))

(defn fork-all
  "Given either two or more functions, or a collection of functions,
   fork them all as `Subtask`s within the given scope.
   
   Returns a vector of `Subtask`s."
  ([scope coll] (mapv #(fork scope %) coll))
  ([scope f1 f2 & fs] (fork-all scope (into [f1 f2] fs))))

(defn fork-map
  "Given a function and a collection, forks a `Subtask` for each element of the 
   collection within the given scope, applying the function to each element.
   
   Returns a vector of `Subtask`s."
  [scope f coll]
  (mapv (fn [v] (fork scope #(f v))) coll))

;; Joiner

(defn joiner
  "Policy can be `:all`, `:any`, `:await`, `:until`, or `:collect`.
   
   `:until` requires a predicate function that is applied to each completed
   `Subtask` and will short-circuit the scope if the predicate returns `true`.

   `:collect` is shorthand for `:until (constantly false)` so all `Subtask`s
   will be returned, regardless of their state.
   
   For the other policies, an exception wrapping function may be provided.
   If a task throws an exception, the function will be applied to it, and
   should return an exception with the original exception as its cause.
   
   Policies cause `join` (or `.join`) to return values as follows:

   * `:all` - a collection of successful `Subtask` results (or throw),
   * `:any` - a single successful `Subtask` result (or throw if none succeed),
   * `:await` - `nil` (or throw),
   * `:until` - a collection of `Subtask`s themselves."
  (^StructuredTaskScope$Joiner
   [policy]
   (case policy
     :all (StructuredTaskScope$Joiner/allSuccessfulOrThrow)
     :any (StructuredTaskScope$Joiner/anySuccessfulOrThrow)
     :await (StructuredTaskScope$Joiner/awaitAllSuccessfulOrThrow)
     :until (throw (IllegalArgumentException. ":until requires a predicate function"))
     :collect (StructuredTaskScope$Joiner/allUntil (constantly false))))
  (^StructuredTaskScope$Joiner
   [policy ex-fn-or-pred]
   (case policy
     :all (StructuredTaskScope$Joiner/allSuccessfulOrThrow ^Function ex-fn-or-pred)
     :any (StructuredTaskScope$Joiner/anySuccessfulOrThrow ^Function ex-fn-or-pred)
     :await (StructuredTaskScope$Joiner/awaitAllSuccessfulOrThrow ^Function ex-fn-or-pred)
     :until (StructuredTaskScope$Joiner/allUntil ^Predicate ex-fn-or-pred)
     :collect (throw (IllegalArgumentException. ":collect does not accept a function")))))

;; Subtask

(defn state
  "Like `(.state subtask)` but returns a keyword representing the state:
   `:failed`, `:success`, `:unavailable`"
  [^StructuredTaskScope$Subtask subtask]
  (keyword (str/lower-case (.name (.state subtask)))))

(defn result
  "`(.get subtask)` without needing type hints."
  [^StructuredTaskScope$Subtask subtask]
  (.get subtask))

(defn exception
  "`(.exception subtask)` without needing type hints."
  [^StructuredTaskScope$Subtask subtask]
  (.exception subtask))

;; Configuration (UnaryFunction)

(defn op-with-name
  "Returns a `UnaryOperator` that adds a name to a `Configuration`.
   
   Although the scope will have a name, that is an internal detail and
   cannot be retrieved from the scope."
  ^UnaryOperator
  [^String name]
  (fn [^StructuredTaskScope$Configuration configuration]
    (.withName configuration name)))

(defn op-with-thread-factory
  "Returns a `UnaryOperator` that adds a thread factory to a `Configuration`.
   
   This allows you to create scopes that use non-virtual threads, or have
   other non-default thread configurations."
  ^UnaryOperator
  [^ThreadFactory factory]
  (fn [^StructuredTaskScope$Configuration configuration]
    (.withThreadFactory configuration factory)))

(defn op-with-named-thread-factory
  "Returns a `UnaryOperator` that creates a named (virtual) thread factory 
   and adds it to a `Configuration`. The `prefix` is used with a `-` to
   create thread names with an incrementing number suffix."
  ^UnaryOperator
  [^String prefix]
  (fn [^StructuredTaskScope$Configuration configuration]
    (let [factory (.factory (.name (Thread/ofVirtual) (str prefix "-") 0))]
      (.withThreadFactory configuration factory))))

(defn op-with-timeout
  "Returns a `UnaryOperator` that adds a timeout to a `Configuration`.
   
   Scopes created with this configuration will cause `.join` to timeout if
   any forked tasks take longer than the specified `Duration`."
  ^UnaryOperator
  [^Duration timeout]
  (fn [^StructuredTaskScope$Configuration configuration]
    (.withTimeout configuration timeout)))

;; Replacement for with-open, for use with scopes

(defmacro with-scope
  "Like `with-open` except it preserves any exception thrown by the body,
   even if the `.close` call throws an exception."
  [bindings & body]
  (when-not (vector? bindings)
    (throw (IllegalArgumentException.
            "with-scope expects a vector for its bindings")))
  (when-not (even? (count bindings))
    (throw (IllegalArgumentException.
            "with-scope expects an even number of forms in binding vector")))
  (cond
    (= (count bindings) 0) `(do ~@body)
    (symbol? (bindings 0)) `(let ~(subvec bindings 0 2)
                              (let [res#
                                    (try
                                      (with-scope ~(subvec bindings 2) ~@body)
                                      (catch Throwable e#
                                        (try ; ensure we still throw the body exception:
                                          (. ~(bindings 0) ~'close)
                                          (catch Throwable c#
                                            (.addSuppressed e# c#)))
                                        (throw e#)))]
                                ;; body succeeded, let close throw if it fails:
                                (. ~(bindings 0) ~'close)
                                res#))
    :else (throw (IllegalArgumentException.
                  "with-scope only allows Symbols in bindings"))))
