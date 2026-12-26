# Code legacy and refactoring

AltoroJ is a bank app from 2008 with no tests. This project makes it safe to change: tests record what it does today, Jenkins checks every change, and SonarQube measures the code before and after three refactorings.

- [details.md](details.md) explains the parts, how to run them and the key decisions.
- [architecture.drawio](architecture.drawio) has a diagram of the app and one of the pipeline.

## Jenkins demo

Jenkins refuses a bad change, then accepts it once it is fixed.

The branch `jenkins-demo` is the same as `main`, except for one deliberate mistake: paying from a credit card no longer adds the 2.50 fee to the card's balance. The card's history still lists the fee, so the mistake is easy to miss by hand. Do not merge this branch.

### Prepare

1. Start Jenkins and SonarQube, as described in [details.md](details.md#pipeline).
2. Bring the branch up to date with `main`. The mistake stays in:

   ```bash
   git switch jenkins-demo
   git merge --no-edit main
   git push
   ```

3. Present the SonarQube results before the demo. Its dashboard shows the last branch scanned, and after the fix that is this one.

### Show the failure

1. Open http://localhost:8081/job/legacy-refactoring/. `jenkins-demo` is red.
2. Click it, then its latest build, then **Pipeline Overview**. "Build and test" failed, so the SonarQube stage was skipped.
3. Go back to the build and open **Tests**. One of the 26 failed: `payingFromACreditCardAddsAFee`, with `expected: <112.92> but was: <110.42>`. The missing 2.50 is the fee.

### Fix it

```bash
git revert --no-edit 5d40ec0
git push
```

`5d40ec0` is the commit with the mistake, and `git revert` adds a new commit that undoes it. Click **Scan Multibranch Pipeline Now** on the page from the first step, or wait up to two minutes. The build then takes about a minute, and the branch turns green.

### Break it again

To repeat the demo, put the mistake back:

```bash
git cherry-pick 5d40ec0
git push
```
