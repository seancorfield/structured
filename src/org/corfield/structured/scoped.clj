;; copyright (c) 2026 Sean Corfield, all rights reserved.

(ns org.corfield.structured.scoped
  "Higher-level abstractions for structured concurrency, building on
   org.corfield.structured. EXPERIMENTAL.
   
   Functions here accept a joiner policy instead of a scope, open a new
   scope with that joiner, fork tasks as needed, and then return the
   result of the join call."
  (:require [org.corfield.structured :as task :refer [with-scope]]))

(set! *warn-on-reflection* true)

(defn fork
  "Fork and join a single task (function), within a new scope, using the 
   specified policy.
   
   Returns the result of the join call, which depends on the policy.
   
   We assume all forked functions are `Callable` since every Clojure function
   returns _something_, even if it is `nil`."
  [policy f]
  (with-scope [s (task/open (task/joiner policy))]
    (task/fork s f)
    (task/join s)))

(defn fork-all
  "Given either two or more functions, or a collection of functions,
   fork them all in a new scope with the specified policy.
   
   Returns the result of the join call, which depends on the policy."
  ([policy coll]
   (with-scope [s (task/open (task/joiner policy))]
     (run! #(task/fork s %) coll)
     (task/join s)))
  ([policy f1 f2 & fs] (fork-all policy (into [f1 f2] fs))))

(defn fork-map
  "Given a function and a collection, forks a task for each element of the 
   collection within a new scope, applying the function to each element.
   
   Returns the result of the join call, which depends on the policy."
  [policy f coll]
   (with-scope [s (task/open (task/joiner policy))]
     (run! (fn [v] (task/fork s #(f v))) coll)
     (task/join s)))
