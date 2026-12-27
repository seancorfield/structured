(ns org.corfield.structured-test
  (:require [lazytest.core :refer [defdescribe expect it]]
            [org.corfield.structured :as sut])) ; system under test

(set! *warn-on-reflection* true)

(defdescribe fork-all-test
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

(defdescribe fork-any-test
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

(defdescribe fork-await-test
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
      (sut/with-scope [s (sut/open (sut/joiner :all))]
        (sut/fork s (constantly :a))
        (sut/fork s (fn [] (throw (ex-info "thrown" {}))))
        (sut/fork s (constantly :c))
        (sut/join s))
      (catch Exception e
        (expect (= java.util.concurrent.ExecutionException (class e)))
        (expect (= clojure.lang.ExceptionInfo (class (ex-cause e))))
        (expect (= "thrown" (ex-message (ex-cause e)))))))
  (it "returns all subtasks"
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
  (it "should return tasks until the predicate is satisfied"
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
