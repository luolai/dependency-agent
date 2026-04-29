# sample-multi-module

A deliberately broken Maven project. Used to verify that `dependency-agent` detects
the three categories of issues it cares about.

## Seeded issues

| Issue | Where | What |
|---|---|---|
| **OVERRIDE** | `module-a/pom.xml` | Hardcodes `fastjson:1.2.70` while the parent's `dependencyManagement` pins `fastjson:1.2.83`. |
| **CONFLICT** | `module-b/pom.xml` | `jackson-databind:2.14.0` (direct) vs `jackson-databind:2.13.0` (transitive via `jackson-dataformat-yaml:2.13.0`). |
| **IMPLICIT** | `module-b/src/.../OrderService.java` | Source imports `org.slf4j.*`, but `slf4j-api` is never declared here — it leaks in transitively via `logback-classic`. |

## Try it

From the repo root:

```bash
# build the agent (one time)
mvn -f pom.xml clean package

# scan the sample, skipping LLM (rule-only)
java -jar target/dependency-agent.jar scan examples/sample-multi-module --skip-llm \
    --report sample-report.md

# scan with LLM analysis (requires config/agent.yml)
cp config/agent.yml.example config/agent.yml   # then edit it
export ANTHROPIC_API_KEY=sk-...
java -jar target/dependency-agent.jar scan examples/sample-multi-module \
    --report sample-report.md
```
