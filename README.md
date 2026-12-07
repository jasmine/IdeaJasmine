# Jasmine IntelliJ Plugin  [![CircleCI](https://circleci.com/gh/jasmine/IdeaJasmine/tree/main.svg?style=svg)](https://circleci.com/gh/jasmine/IdeaJasmine/tree/main)

This adds a new run configuration to IntelliJ (and IntelliJ based IDEs) that runs Jasmine and displays the results in the test console.

## Usage

### Installation
1. In your IDE preferences, go to the "Plugins" node  
    * You can install it directly from [jetbrains](https://plugins.jetbrains.com/plugin/10449-jasmine)
    * Or download from [release page](https://github.com/jasmine/IdeaJasmine/releases) and "Install plugin from disk"
    * If you really want to be on the cutting edge, you can download the build artifact from the latest build [on Circle CI](https://app.circleci.com/pipelines/github/jasmine/IdeaJasmine?branch=main)
2. Restart your IDE

### Configure
1. In the "Run" menu, click on "Edit Configurations", there should be a new "Jasmine" default configuration
1. Click the "+" to add a new configuration and select "Jasmine" as the template
1. Fill in your Node.js interpreter and select the correct Jasmine package and set any other options you want
1. Run your tests!

### Running specs in a browser with jasmine-browser-runner
Set "Runner" to "Browser (jasmine-browser-runner)" to run your specs with
[jasmine-browser-runner](https://github.com/jasmine/jasmine-browser-runner) instead of Node. The results show up in
the test console like those of the Node runner, and running a single spec file, suite or spec works the same way.

* You usually don't have to choose: when a project has jasmine-browser-runner set up (installed, or configured in
  `spec/support/jasmine-browser.mjs`, `.js` or `.json`) and not the `jasmine` package, running a spec from the gutter
  or the context menu picks the browser runner, and so does running a `jasmine-browser.*` config file.
* "Jasmine config file" is your `jasmine-browser` config. Leave it empty to use the runner's default locations.
* Put runner options in "Extra Jasmine options", e.g. `--browser=firefox`.
* Debugging is not supported with the browser runner, because the specs run in the browser rather than in Node.
  Start `jasmine-browser-runner serve` and use the browser's developer tools, or a JavaScript Debug run configuration
  pointed at the server's URL.

## Development

This plugin uses the [Gradle IntelliJ Plugin](https://github.com/JetBrains/gradle-intellij-plugin) for downloading
IntelliJ dependencies and packaging.

The code for the plugin is written in [Kotlin](http://kotlinlang.org/)

Local builds expect to be run on JDK-17, but higher might also work. Managing multiple Java versions is possible
with something like [SDKMan](https://sdkman.io/) 

### Building
Build and test the plugin with:  
`./gradlew build`

Build the plugin zip with:
`./gradlew buildPlugin`

The distribution zip will be available at `build/distributions/IdeaJasmine-{version}.zip`

### Testing
Run IntelliJ IDEA with this plugin installed:  
`./gradlew runIde`
