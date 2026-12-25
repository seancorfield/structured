(ns org.corfield.structured-test
  (:require [lazytest.core :refer [defdescribe expect it]]
            [org.corfield.structured :as sut])) ; system under test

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
