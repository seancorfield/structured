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
   specified policy, which defaults to `:any`.
   
   Returns the result of the join call, which depends on the policy.
   For the default of `:any`, returns a single result from invoking `f`.
   
   We assume all forked functions are `Callable` since every Clojure function
   returns _something_, even if it is `nil`."
  ([f] (fork :any f))
  ([policy f]
   (with-scope [s (task/open (task/joiner policy))]
     (task/fork s f)
     (task/join s))))

(defn fork-all
  "Given either two or more functions, or a collection of functions,
   fork them all in a new scope (with a policy of `:all`).

   Returns a collection of results from invoking each function."
  ([coll]
   (with-scope [s (task/open (task/joiner :all))]
     (run! #(task/fork s %) coll)
     (task/join s)))
  ([f1 f2 & fs]
   (fork-all (into [f1 f2] fs))))

(defn fork-map
  "Given a function and a collection, forks a task for each element of the 
   collection within a new scope with the specified policy, applying the 
   function to each element. The policy defaults to `:all`.
   
   Returns the result of the join call, which depends on the policy.
   For the default of `:all`, returns a collection of results from 
   applying `f` to each element of `coll`."
  ([f coll] (fork-map :all f coll))
  ([policy f coll]
   (with-scope [s (task/open (task/joiner policy))]
     (run! (fn [v] (task/fork s #(f v))) coll)
     (task/join s))))

(defn fork-vals
  "Given a hash map where the values are functions, forks a task for each
   of them within a new scope (with a default configuration).
   
   Returns a hash map with the same keys, where each value is the result of
   invoking the corresponding function."
  [m]
  (with-scope [s (task/open)]
    (let [tasks (update-vals m #(task/fork s %))]
      (task/join s)
      ;; all tasks completed at this point: lift the values
      (update-vals tasks task/result))))
