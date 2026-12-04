# Repository settings

Canonical nonsecret local mirror for `heatwaveqc/Tyr-Economy`. GitHub remains authoritative. Owner-authorized [Standards #103](https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103) administrative rollout; [verified readback](https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875). Existing owner-local GitHub CLI identity `heatwaveqc`; workstream Codex. Verified at **2026-12-04T22:48:55Z**. No secret values, release settings, callers or executor activation changed.

## Verified scalar settings

Repository variable `TYR_NATIVE_INTEGRATION_ENABLED` is verified **unset**, represented as null below: direct authenticated GET returned 404 and successful complete variable inventory omitted it. This is a disabled state allowed by the reviewed installation contract, not unknown visibility. No environment scope was inferred or changed. Mirror fields were read back from the live repository.

<!-- tyr-settings:begin -->
```json
{
  "repository": "heatwaveqc/Tyr-Economy",
  "schema": 1,
  "settings": {
    "actions.setting.allowed_actions": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": "all",
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "actions.setting.can_approve_pull_request_reviews": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": false,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "actions.setting.default_workflow_permissions": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": "read",
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "actions.setting.enabled": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": true,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "actions.variable.TYR_NATIVE_INTEGRATION_ENABLED": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": null,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "repository.allow_auto_merge": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": false,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "repository.allow_merge_commit": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": true,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    },
    "repository.delete_branch_on_merge": {
      "authorization": "https://github.com/heatwaveqc/Tyr-Development-Standards/issues/103",
      "evidence": "https://github.com/heatwaveqc/Tyr-Economy/issues/9#issuecomment-7426368875",
      "kind": "nonsecret",
      "value": true,
      "verified_at": "2026-12-04T22:48:55Z",
      "verified_by": "heatwaveqc",
      "workstream": "Codex Standards #103 administrative rollout"
    }
  }
}
```
<!-- tyr-settings:end -->

## Verified native protection

Repository ID `1479774777`; default and intended integration target `main`. Exact-main existing scoped module run [47441034043](https://github.com/heatwaveqc/Tyr-Economy/actions/runs/47441034043) PASS on `3bec19fc66ae17bd9699044bc1765e99fa6d94b3` before rule creation. Native job/check 145418503439 is `compile-and-test`, GitHub Actions app15368, success.

Created [Protect Main 28790561](https://github.com/heatwaveqc/Tyr-Economy/rules/28790561) after owner requested immediate configuration readiness. Owner-template baseline, context adapted only to actual observed product check. Live ruleset, effective branch rules and protected-branch readbacks PASS:

- Active, main-only, no exclusions; owner-visible bypass actors `[]`; `current_user_can_bypass: never`.
- Required PR, zero mandatory platform approvals, strict freshness and app-bound `compile-and-test`.
- Deletion/non-fast-forward protection. Merge commits remain enabled; auto-merge remains disabled.
- Zero native approvals does not waive critical semantic review and a scoped authenticated grant.
- Ordinary runner omission is not an empty/no-bypass claim; use accepted reviewed-baseline/native-enforcement policy.

Exact conditions: `{"ref_name": {"exclude": [], "include": ["refs/heads/main"]}}`. Exact reviewed rules:

```json
[
  {
    "type": "deletion"
  },
  {
    "type": "non_fast_forward"
  },
  {
    "type": "pull_request",
    "parameters": {
      "required_approving_review_count": 0,
      "dismiss_stale_reviews_on_push": false,
      "required_reviewers": [],
      "require_code_owner_review": false,
      "require_last_push_approval": false,
      "required_review_thread_resolution": false,
      "require_extra_approval_for_unattributed_changes": true,
      "allowed_merge_methods": [
        "merge",
        "squash",
        "rebase"
      ]
    }
  },
  {
    "type": "required_status_checks",
    "parameters": {
      "strict_required_status_checks_policy": true,
      "do_not_enforce_on_create": false,
      "required_status_checks": [
        {
          "context": "compile-and-test",
          "integration_id": 15368
        }
      ]
    }
  }
]
```

## Actions and gate evidence

Actions policy remains `all`. Default workflow token is read-only; Actions cannot approve PRs. Shared provider is public and same owner; no new wildcard, token, permissions or credentials were introduced. Actual reusable resolution with the caller-local token remains hosted acceptance.

Observed workflow ID `437623696`, path `.github/workflows/economy-module-ci.yml`, workflow blob `02e176d22e3c726037e61bc5673b9a448e9b135b`. Historical exact-main evidence does not substitute for a future ordinary PR receipt. Ordered successful native job steps:

- `Set up job`: success
- `Checkout exact Economy candidate`: success
- `Record exact prospective merge evidence`: success
- `Checkout immutable public dependency lock`: success
- `Run actions/setup-java@v4`: success
- `Run gradle/actions/setup-gradle@v4`: success
- `Run actions/setup-python@v5`: success
- `Verify immutable dependency input and fetch scoped classpath`: success
- `Fetch and verify published Tyr Library`: success
- `Run standalone resolver fixture and recipe census regressions`: success
- `Prepare isolated legacy audit layout`: success
- `Legacy module source checks and exact provider ABI audits`: success
- `Audit frozen valuation conversion hook ABI (Type A only)`: success
- `Compile standalone module and execute JUnit tests`: success
- `Verify module identity and pinned Jade dependency closure`: success
- `Post Run actions/setup-python@v5`: success
- `Post Run gradle/actions/setup-gradle@v4`: success
- `Post Run actions/setup-java@v4`: success
- `Post Checkout immutable public dependency lock`: success
- `Post Checkout exact Economy candidate`: success
- `Complete job`: success

## Adoption disposition

Administrative settings are ready for integrator adoption; the missing-protection gap is resolved. Existing product gate uses `Checkout exact Economy candidate` and `candidate=%H tree=%T parents=%P`. Local integrator must ensure reviewed shared-profile identity compatibility while preserving `compile-and-test` and independent product validation. No gate was renamed or weakened. Control/ledger identity, exact allowed paths, QA map, thin caller and shadow/native/replay/revocation acceptance remain local workstream obligations.

Governance `613440fc962af4b7649c81b0d2ac270ef9634b84`; executable source pin `cdcb79e1dbd68929de0bd49c0c6af2f55e9be8f4`. [Installation contract](https://github.com/heatwaveqc/Tyr-Development-Standards/blob/613440fc962af4b7649c81b0d2ac270ef9634b84/docs/integration-consumer-installation.md). Reconcile mirror/config on actual settings changes; no native activation or game/release acceptance is asserted.
