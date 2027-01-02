;; copyright (c) 2026 Sean Corfield, all rights reserved.

(ns org.corfield.structured.scoped
  "Higher-level abstractions for structured concurrency, building on
   org.corfield.structured. EXPERIMENTAL.
    
   Functions here open a new scope, fork tasks as needed, call join,
   and then return an appropriate result, often the result of the join call.
    
   Some functions accept a joiner policy, which determines how task results
   are combined and returned."
  (:require [org.corfield.structured :as task :refer [with-scope]]))

(set! *warn-on-reflection* true)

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
  "Like `update-vals` but forks each application of `f` to the values within
   a new scope (with a default configuration).

   If `f` is omitted, the default behavior is to treat the value itself as
   a task (a zero-argument function) to be forked.
   
   Returns a hash map with the same keys, where each value is the result of
   invoking the corresponding function."
  ([m] (fork-vals m #(%)))
  ([m f]
   (with-scope [s (task/open)]
     (let [tasks (update-vals m (fn [v] (task/fork s #(f v))))]
       (task/join s)
       ;; all tasks completed at this point: lift the values
       (update-vals tasks task/result)))))
