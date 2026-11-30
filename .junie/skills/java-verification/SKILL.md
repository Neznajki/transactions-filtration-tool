---
name: java-skills
description: Verify Java changes in this Maven project with focused tests and report failures or environment blockers.
---

# Java verification

- Identify the tests relevant to the changed behavior, including edge cases.
- Run focused tests after each change, then run `mvn test` when full-suite verification is appropriate.
- The project targets Java 17; use a compatible JDK and Maven.
- Investigate failures without disabling or weakening tests, and report any failures or environment blockers.
- try to follow clean code principles.
- try to use SOLID principles.
- cleanup code in case of duplication or complexity.
- cleanup code in case functionality gets outdated.