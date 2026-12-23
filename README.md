# Automation of the custom build

This branch contains only the workflow that builds "SmartTube custom", a personal build of [SmartTube](https://github.com/yuliskov/SmartTube).

- Runs daily. Builds if there is a new upstream beta or if a feature branch changed.
- Merges the branches listed in `scripts/config.sh` into the upstream tag. Known conflicts are solved like in the `custom` branch.
- Nothing is published if a merge, a test or the build fails.
- After solving a new conflict locally, push the `custom` branch and start the workflow again.
- GitHub disables the daily run after 60 days without activity in this repository. Enable it again with `gh workflow enable custom-build.yml`.
- The signing key is available only to the `release` job, which doesn't run any upstream code.
