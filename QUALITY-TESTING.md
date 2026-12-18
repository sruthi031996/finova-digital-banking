# Finova advanced quality checks
Run from repository root with local backend running. No paid API, Pact broker or cloud service required.

## Performance
Install k6 with `brew install k6`. Run `k6 run -e PROFILE=smoke performance/load.js`, then `k6 run -e PROFILE=load performance/load.js` and `k6 run -e PROFILE=stress performance/load.js`. These are read-only public status endpoint baselines, not banking transaction throughput benchmarks. Thresholds are initial local targets, not production SLAs. Save output if desired.

## Contracts
`cd contracts && npm install && npm run consumer && npm run provider && cd ..`. Pact generates a contract from two interactions and verifies against the running Spring Boot provider. This is a small consumer expectation harness, not full React integration. Commit package-lock.json and generated pact after verification; do not commit node_modules.

## AI-assisted testing
From repository root launch `claude`, paste the contents of ai-testing/prompt.md, review its proposed file access, then exit and run `node ai-testing/validate.mjs`. Review each scenario using ai-testing/review.md. Ask Claude to implement only approved scenarios in automation, review diff and run tests. Structural validation does not prove correctness. Claude usage is subject to existing plan limits. No API key needed for an already authenticated Claude Code session.
