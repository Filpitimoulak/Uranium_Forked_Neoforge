# Release flow

```mermaid
flowchart TD
    issue[Approved issue] --> branch[Team: branch]
    issue --> fork[Everyone else: fork]
    branch --> pr1[Pull request and CI]
    fork --> pr2[Pull request and CI]
    pr2 --> review[Review]
    pr1 --> nightly[nightly]
    review --> nightly
    nightly --> ci{CI on nightly}
    ci -- passes --> main[main]
    ci -- fails --> issue
    main --> rc[Release candidate]
    rc --> trials{Trials}
    trials -- pass --> release[GitHub release]
    trials -- fail --> issue
```

## Merge into nightly

The team works on branches in this repository. Everyone else works from a fork, as described in [CONTRIBUTING.md](../CONTRIBUTING.md).

CI builds the jar, runs the tests of the issue helper, and checks that no jars are in the repository and that the JSON files are valid. It doesn't start the game, so somebody has to do that.

Someone with write access comments `/merge` on the pull request. The merge bot waits for CI and merges when:

- the pull request targets `nightly` and isn't a draft
- CI passed on its latest commit
- nobody on the team is still asking for changes
- a team member approved the latest commit, if it comes from a fork

If someone pushes while the bot is waiting, it stops and needs a new `/merge`. It replies with the reason whenever it can't merge.

GitHub enforces the review too. `nightly` requires a `review` status, and the bot sets it only after checking the approval. Until then the merge button is blocked, also for pull requests from the team.

A later request for changes doesn't take the `review` status back. Until there is a new commit the merge button stays open, so look at the reviews before you merge by hand.

The files in [CODEOWNERS](../.github/CODEOWNERS) also need the approval of one of the owners named there, who can't be the author.

The bot leaves changes to `.github/` and `tools/github/` alone. A maintainer reviews those, comments `/merge` so that the bot sets the `review` status, and then merges them by hand.

## From nightly to main

Every merge into `nightly` starts the Nightly workflow. When its checks pass, it moves `main` forward to that commit. When they fail, `main` stays where it is. Fix `nightly` with a new pull request.

GitHub only accepts a commit on `main` if the Nightly checks passed on it.

## Make a release candidate

First set the version you want to release as `mod_version` in `gradle.properties`, such as `0.1.3`, and bring that to `main` with a pull request. Then run the workflow:

```sh
gh workflow run rc.yml
```

It builds the jar from the current `main` and publishes a pre-release named `v0.1.3-rc.1`. The next candidate for the same version is `v0.1.3-rc.2`. The workflow also opens a trial issue with a checklist and the SHA-256 of the jar. Leave that line in the issue as it is, the release compares it.

## Run the trials

Play the release candidate and tick off the trial issue. Report each problem as its own issue and link it there.

- If the candidate is good, close the trial issue as completed.
- If it isn't, close it as not planned. Fix the problems through `nightly`, then make a new candidate.

## Publish the release

```sh
gh workflow run release.yml -f rc=v0.1.3-rc.1
```

The workflow stops unless that candidate's trial issue was closed as completed and the jar still has the SHA-256 that the issue names. It publishes `v0.1.3` from the same commit, with the same jar that was tried.

You can also start both workflows from the Actions tab.
