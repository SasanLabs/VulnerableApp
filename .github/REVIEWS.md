# Code Review Guidelines

Use this checklist when reviewing code changes in OWASP VulnerableApp. These guidelines can be followed by human contributors and AI coding assistants.

## Review Checklist

### 1. Requirement
- Does the implementation satisfy the issue or pull request requirements?
- Are all requested changes addressed?
- Are there any unrelated changes?

### 2. Architecture and Consistency
- Is the implementation consistent with the existing project architecture?
- Does it follow the existing coding patterns and conventions?
- Are existing components reused where appropriate?

### 3. Regression Risks
- Could the changes affect existing functionality?
- Could they affect other vulnerability levels or application components?
- Could they impact related repositories in the VulnerableApp ecosystem?

### 4. Tests
- Are relevant tests present or updated?
- Do the relevant tests pass?
- Are additional tests needed to cover the changes?

### 5. Security and Compatibility
- Could the changes introduce unintended security issues?
- Are there compatibility concerns with existing components or integrations?
- Are intentionally vulnerable scenarios preserved unless the issue explicitly requests a change?

### 6. Complexity and Maintainability
- Is the solution unnecessarily complex?
- Can it be simplified without changing the expected behaviour?
- Is the code and documentation clear enough for future contributors?

## Review Outcome

After reviewing, provide a short summary containing:

- Issues identified, if any.
- Potential risks or required improvements.
- Tests checked and their results.
- Any areas that could not be verified.

Do not claim that a test passed unless it was actually executed.

For project-specific architecture, safety requirements and validation commands, refer to [AGENTS.md](AGENTS.md) and [CONTRIBUTING.md](CONTRIBUTING.md).
