# Tyr-Economy — agent bootstrap and local contract

Shared repository: heatwaveqc/Tyr-Development-Standards
Governance ref: main (resolve full SHA at session startup)
Profile: Minecraft

Resolve current [shared main](https://github.com/heatwaveqc/Tyr-Development-Standards/blob/main/AGENTS.md) SHA at startup; retrieve shared core, applicable routes and Minecraft profile at that exact SHA. Recheck before mutations/build decisions, material scope changes and handoff; reload at a safe transaction boundary. If unavailable stop affected mutations. Follow [adoption and downstream review](https://github.com/heatwaveqc/Tyr-Development-Standards/blob/main/workflows/adoption.md) and [integration-manager role](https://github.com/heatwaveqc/Tyr-Development-Standards/blob/main/roles/integration-manager.md). Before build selection/dispatch, flag open standards-review issues, applicable tooling upgrades, compatibility gaps, owner and next action. Executable CI/build tooling and software artifact pins remain immutable; preserve stricter local authority and QA gates.

## Local contract
- Purpose: Standalone reusable economy services and gameplay functionality; survey existing implementations and ownership before migration. Pack-specific pricing, currencies, shops, EMC policies and balance remain in pack repositories unless explicitly approved as reusable product defaults.
- State: standalone source/build baseline integrated on main with scoped module compilation, tests and native archive verification. Installed pack cutover, further product feature acceptance and release publication remain separate; preserve donor provenance and existing work ownership.
- Design: approved decisions in linked GitHub issues and reviewed docs; distinguish proposals. Preserve donor history, licenses, tests, IDs, save compatibility and provenance. No duplicate active implementations.
- Writers: one writer per coherent scope. Owner #103 delegates routine approved engineering integration and this infrastructure cutover to the designated ecosystem integrator/Codex, subject to technical review, native protection, bounded authenticated grants and exact candidate CI. No repeated owner merge click; novel design, distribution rights and destructive ref actions remain owner decisions.
- Branches: main is the only permanent branch initially; temporary issue-linked PR branches from main. Initial empty-repo governance commit is bootstrap only. No force pushes or unapproved retirement.
- Checks: actual main/ordinary PR Module CI, shared pinned module / verify plus enforced compile-and-test success wrapper, product-owned dependency preparation and native archive checks. Require exact current candidate and successful exact-main evidence for release; source CI is not gameplay acceptance.
- Runtime/release: use the [canonical release procedure](docs/MODULE-RELEASE.md) and local console. An explicit owner request to prepare/stage an eligible version authorizes the agent to operate the trusted bridge, without another Actions click. Owner manually publishes the verified draft. No unsolicited stage, full game/pack build, consumer pin cutover or publication; no secrets in source.
- Work ledger: existing GitHub issues/PRs and current shared statuses. Standards #103 authorizes reviewed infrastructure automation and production-eligibility cutover; actual installed pinned limits apply until their compatible replacement is integrated. Routine source work uses the approved grant/queue route; do not infer authority from green CI.
- Dependency direction: standards govern; library never depends on products; products may depend on approved library artifacts; packs own integration and pack-specific data. Any shared extraction needs demonstrated consumers, narrow contracts, regression evidence and reviewed migration.

Minecraft target for initial migration investigation: 1.21.1 NeoForge; verify exact loader, mappings, Java and dependency versions from donor before selecting build configuration.
