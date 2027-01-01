(ns build
  "structured's build script. Entirely driven by `bb`."
  (:require [babashka.deps-deploy :as dd]
            [babashka.tasks :refer [shell]]
            [clojure.tools.build.api :as b]
            [clojure.tools.deps.edn :as deps]))

(def lib 'org.corfield/structured)
(def version (-> (deps/project-deps) :aliases :neil :project :version))
(def snapshot
  (let [[_ m-m rel] (re-find #"(.*)\.(\d+)$" version)]
    (str m-m "." (inc (parse-long rel)) "-SNAPSHOT")))
(def class-dir "target/classes")

(defn- pom-template [version]
  [[:description "A Clojure wrapper for Java's structured concurrency."]
   [:url "https://github.com/seancorfield/structured"]
   [:licenses
    [:license
     [:name "Eclipse Public License 2.0"]
     [:url "https://www.eclipse.org/legal/epl-2.0"]]]
   [:developers
    [:developer
     [:name "Sean Corfield"]]]
   [:scm
    [:url "https://github.com/seancorfield/structured"]
    [:connection "scm:git:https://github.com/seancorfield/structured.git"]
    [:developerConnection "scm:git:ssh:git@github.com:seancorfield/structured.git"]
    [:tag (str "v" version)]]])

(defn- jar-opts [opts]
  (let [version (if (:snapshot opts) snapshot version)]
    (assoc opts
           :lib lib   :version version
           :jar-file  (format "target/%s-%s.jar" lib version)
           :basis     (b/create-basis {})
           :class-dir class-dir
           :target    "target"
           :src-dirs  ["src"]
           :pom-data  (pom-template version))))

(defn jar "Build the JAR file."
  {:org.babashka/cli {:spec {:snapshot {:coerce :boolean}}}}
  [opts]
  (b/delete {:path "target"})
  (let [opts (jar-opts opts)]
    (println "\nWriting pom.xml...")
    (b/write-pom opts)
    (println "\nCopying source...")
    (b/copy-dir {:src-dirs ["resources" "src"] :target-dir class-dir})
    (println "\nBuilding" (:jar-file opts) "...")
    (b/jar opts))
  opts)

(defn deploy "Deploy the JAR to Clojars."
  {:org.babashka/cli {:spec {:snapshot {:coerce :boolean}}}}
  [opts]
  (let [{:keys [jar-file] :as opts} (jar-opts opts)]
    (when-not (:snapshot opts) ; to try to avoid deploying while a snapshot is in progress:
      (Thread/sleep (* 1 60 1000)))
    (dd/deploy {:installer :remote :artifact (b/resolve-path jar-file)
                :pom-file (b/pom-path (select-keys opts [:lib :class-dir]))}))
  opts)

;; test-related tasks:

(defn run-tests "Run the test suite for various Clojure versions and databases."
  {:org.babashka/cli {:spec {:all-versions {:coerce :boolean}
                             :clj          {} ; string
                             }}}
  [opts]
  (let [versions (if (:all-versions opts)
                   ["1.12" "1.13"]
                   [(str "1." (:clj opts "12"))])]
    (doseq [v versions]
      (println "\nTesting Clojure" v)
      (shell "clojure"
             (str "-M"
                  ":" v
                  ":test:runner")))))
