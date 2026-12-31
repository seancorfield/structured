;; copyright (c) 2026 Sean Corfield, all rights reserved.

(ns org.corfield.structured.scoped-test
  (:require [lazytest.core :refer [defdescribe expect it]]
            [org.corfield.structured :as task]
            [org.corfield.structured.scoped :as sut]) ; system under test
  )

(set! *warn-on-reflection* true)

(defdescribe fork-all-test
  (it "should produce the results in order"
    (expect (= [:a :b :c]
               (sut/fork-all (constantly :a) (constantly :b) (constantly :c))))
    (expect (= [:a :b :c]
               (sut/fork-all [(constantly :a) (constantly :b) (constantly :c)])))))

(defdescribe fork-map-test
  (it "should produce the results in order"
    (expect (= [:a :b :c]
               (sut/fork-map keyword ["a" "b" "c"])))
    (expect (= [:a :b :c]
               (sut/fork-map :all keyword ["a" "b" "c"])))
    (expect (= [:a :b :c]
               (mapv task/result ; collect produces tasks:
                     (sut/fork-map :collect keyword ["a" "b" "c"])))))
  (it "should process each element (in some order)"
    (let [seen (atom #{})]
      (expect (nil? (sut/fork-map :await
                                  #(swap! seen conj (keyword %))
                                  ["a" "b" "c"])))
      (expect (= #{:a :b :c} @seen))))
  (it "should produce a single element (from the possible results)"
    (expect (contains? #{:a :b :c}
                       (sut/fork-map :any keyword ["a" "b" "c"])))))

(defdescribe fork-vals-test
  (it "should produce a map with the same structure as the input"
    (expect (= {:a :a :b :b :c :c}
               (sut/fork-vals {:a (constantly :a)
                               :b (constantly :b)
                               :c (constantly :c)})))
    (expect (= {:a :a :b :b :c :c}
               (sut/fork-vals {:a "a" :b "b" :c "c"} keyword)))))
