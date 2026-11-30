# Clean code and testing

- Use descriptive names and keep methods focused on one responsibility.
- Prefer simple, readable code and follow existing project conventions.
- Avoid duplication and unnecessary complexity; keep changes focused.
- Handle errors explicitly and add comments only when they clarify intent that the code cannot express.
- Add or update tests for behavior changes, including relevant edge cases.
- After each change, run the relevant tests; run `mvn test` for the full suite when appropriate. Report any failures or blockers rather than skipping them.