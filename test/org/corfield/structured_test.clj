;; copyright (c) 2026 Sean Corfield, all rights reserved.

(ns org.corfield.structured-test
  (:require [lazytest.core :refer [defdescribe expect it]]
            [org.corfield.structured :as sut]) ; system under test
  (:import (java.time Duration)
           (java.util.concurrent Executors)))

(set! *warn-on-reflection* true)

(defdescribe join-all-test
  (it "should produce the results in order"
    (expect (= [:a :b :c]
               (sut/with-scope [s (sut/open (sut/joiner :all))]
                 (sut/fork s (constantly :a))
                 (sut/fork s (constantly :b))
                 (sut/fork s (constantly :c))
                 (sut/join s))))
    (expect (= [:a :b :c]
               (sut/with-scope [s (sut/open (sut/joiner :all))]
                 (sut/fork-all s (constantly :a) (constantly :b) (constantly :c))
                 (sut/join s))))
    (expect (= [:a :b :c]
               (sut/with-scope [s (sut/open (sut/joiner :all))]
                 (sut/fork-all s [(constantly :a) (constantly :b) (constantly :c)])
                 (sut/join s))))
    (expect (= [:a :b :c]
               (sut/with-scope [s (sut/open (sut/joiner :all))]
                 (sut/fork-map s keyword ["a" "b" "c"])
                 (sut/join s))))))

(defdescribe join-any-test
  (it "should produce a single result"
    (expect (contains? #{:a :b :c}
                       (sut/with-scope [s (sut/open (sut/joiner :any))]
                         (sut/fork s (constantly :a))
                         (sut/fork s (constantly :b))
                         (sut/fork s (constantly :c))
                         (sut/join s))))
    (expect (contains? #{:a :b :c}
                       (sut/with-scope [s (sut/open (sut/joiner :any))]
                         (sut/fork-all s (constantly :a) (constantly :b) (constantly :c))
                         (sut/join s))))
    (expect (contains? #{:a :b :c}
                       (sut/with-scope [s (sut/open (sut/joiner :any))]
                         (sut/fork-all s [(constantly :a) (constantly :b) (constantly :c)])
                         (sut/join s))))
    (expect (contains? #{:a :b :c}
                       (sut/with-scope [s (sut/open (sut/joiner :any))]
                         (sut/fork-map s keyword ["a" "b" "c"])
                         (sut/join s))))))

(defdescribe join-await-test
  (it "should produce no result"
    (expect (nil? (sut/with-scope [s (sut/open)]
                    (sut/fork s (constantly :a))
                    (sut/fork s (constantly :b))
                    (sut/fork s (constantly :c))
                    (sut/join s))))
    (expect (nil? (sut/with-scope [s (sut/open (sut/joiner :await))]
                    (sut/fork s (constantly :a))
                    (sut/fork s (constantly :b))
                    (sut/fork s (constantly :c))
                    (sut/join s))))
    (expect (nil? (sut/with-scope [s (sut/open (sut/joiner :await))]
                    (sut/fork-all s (constantly :a) (constantly :b) (constantly :c))
                    (sut/join s))))
    (expect (nil? (sut/with-scope [s (sut/open (sut/joiner :await))]
                    (sut/fork-all s [(constantly :a) (constantly :b) (constantly :c)])
                    (sut/join s))))
    (expect (nil? (sut/with-scope [s (sut/open (sut/joiner :await))]
                    (sut/fork-map s keyword ["a" "b" "c"])
                    (sut/join s))))))

(defn- wrap-ex [ex]
  (Exception. "wrapped" ex))

(defdescribe fork-throw-test
  (it "should throw on join"
    (try
      (sut/with-scope [s (sut/open)]
        (sut/fork s (constantly :a))
        (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
        (sut/fork s (constantly :c))
        (sut/join s))
      (catch Exception e
        (expect (= java.util.concurrent.ExecutionException (class e)))
        (expect (= clojure.lang.ExceptionInfo (class (ex-cause e))))
        (expect (= "thrown" (ex-message (ex-cause e))))))
    (try
      (sut/with-scope [s (sut/open (sut/joiner :await wrap-ex))]
        (sut/fork s (constantly :a))
        (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
        (sut/fork s (constantly :c))
        (sut/join s))
      (catch Exception e
        (expect (= Exception (class e)))
        (expect (= "wrapped" (ex-message e)))
        (expect (= clojure.lang.ExceptionInfo (class (ex-cause e))))
        (expect (= "thrown" (ex-message (ex-cause e)))))))
  (it "should throw on join all"
    (try
      (sut/with-scope [s (sut/open (sut/joiner :all))]
        (sut/fork s (constantly :a))
        (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
        (sut/fork s (constantly :c))
        (sut/join s))
      (catch Exception e
        (expect (= java.util.concurrent.ExecutionException (class e)))
        (expect (= clojure.lang.ExceptionInfo (class (ex-cause e))))
        (expect (= "thrown" (ex-message (ex-cause e))))))
    (try
      (sut/with-scope [s (sut/open (sut/joiner :all wrap-ex))]
        (sut/fork s (constantly :a))
        (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
        (sut/fork s (constantly :c))
        (sut/join s))
      (catch Exception e
        (expect (= Exception (class e)))
        (expect (= "wrapped" (ex-message e)))
        (expect (= clojure.lang.ExceptionInfo (class (ex-cause e))))
        (expect (= "thrown" (ex-message (ex-cause e)))))))
  (it "should not throw on join collect"
    (let [[a b c]
          (sut/with-scope [s (sut/open (sut/joiner :collect))]
            (sut/fork s (constantly :a))
            (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
            (sut/fork s (constantly :c))
            (sut/join s))]
      (expect (= :success (sut/state a)))
      (expect (= :a       (sut/result a)))
      (expect (= :failed  (sut/state b)))
      (expect (= clojure.lang.ExceptionInfo (class (sut/exception b))))
      (expect (= "thrown" (ex-message (sut/exception b))))
      (expect (= :success (sut/state c)))
      (expect (= :c       (sut/result c))))))

(defdescribe until-test
  (it "should return tasks, stopping when the predicate is satisfied"
    (let [tasks
          (sut/with-scope [s (sut/open (sut/joiner :until #(= :success (sut/state %))))]
            (sut/fork s (constantly :a))
            (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
            (sut/fork s (constantly :c))
            (sut/join s))]
      (expect (= 3 (count tasks)))
      (expect (some #(= :success (sut/state %)) tasks))
      ;; other tasks may have failed or been canceled:
      (expect (some (comp #{:failed :unavailable} sut/state) tasks)))
    (let [tasks
          (sut/with-scope [s (sut/open (sut/joiner :until #(= :failed (sut/state %))))]
            (sut/fork s (constantly :a))
            (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
            (sut/fork s (constantly :c))
            (sut/join s))]
      (expect (= 3 (count tasks)))
      (expect (some #(= :failed (sut/state %)) tasks))
      ;; other tasks may have succeeded or been canceled:
      (expect (some (comp #{:success :unavailable} sut/state) tasks)))))

(defdescribe configuration-test
  (it "should set the scope name"
    (sut/with-scope [_ (sut/open (sut/op-with-name "test"))]
      ;; the name is purely for monitoring etc so we can't check it
      (expect true)))
  (it "should set a timeout"
    (sut/with-scope [s (sut/open (sut/joiner :collect)
                                 (sut/op-with-timeout (Duration/ofMillis 2000)))]
      ;; long timeout, it succeeds:
      (sut/fork s (fn [] (Thread/sleep 1000) :done))
      (let [[task] (sut/join s)]
        (expect (= :success (sut/state task)))
        (expect (= :done (sut/result task)))))
    (sut/with-scope [s (sut/open (sut/joiner :collect)
                                 (sut/op-with-timeout (Duration/ofMillis 100)))]
      ;; short timeout, it is canceled:
      (sut/fork s (fn [] (Thread/sleep 1000) :done))
      (let [[task] (sut/join s)]
        (expect (= :unavailable (sut/state task))))))
  (it "should set the thread factory"
    (sut/with-scope [s (sut/open (sut/op-with-thread-factory
                                  (Executors/defaultThreadFactory)))]
      (let [t (atom nil)]
        (sut/fork s #(reset! t (.getName (Thread/currentThread))))
        (sut/join s)
        (expect (re-find #"pool-\d+-thread-\d+" @t))))
    (sut/with-scope [s (sut/open (sut/op-with-named-thread-factory
                                  "test"))]
      (let [t (atom nil)]
        (sut/fork s #(reset! t (.getName (Thread/currentThread))))
        (sut/join s)
        (expect (re-find #"test-\d+" @t))))))
