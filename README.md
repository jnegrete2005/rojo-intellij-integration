# rojo-intellij-integration

![Build](https://github.com/jnegrete2005/rojo-intellij-integration/workflows/Build/badge.svg)

> Rojo + Roblox integration for IntelliJ IDEA, so you can create, initialize, and run projects without leaving the IDE.

## Overview
 We decided to create this plugin in response to several issues we found in github: https://github.com/rojo-rbx/rojo/issues/976

`rojo-intellij-integration` adds a set of tools for working with Rojo-based Roblox projects directly from IntelliJ:

- create a new **Rojo (Roblox)** project from the **New Project** wizard
- generate the base project structure with `default.project.json`
- install Rojo automatically or use a custom executable path
- start and stop `rojo serve` from inside the IDE
- monitor project state from the **Tool Window** and the **status bar**
- validate `.project.json` files through an integrated JSON schema

## Features

### Project template

The plugin includes a custom **Module Builder** (`RojoModuleBuilder`) so a project type like this appears in the project wizard:

- **Rojo (Roblox)**

From there, users can create a base project that Rojo later syncs with Roblox.

### Rojo Tool Window

The side panel provides quick access to the core workflow:

- install Rojo
- initialize the project
- start the server
- stop the server
- inspect the process output in the embedded console

### Status bar indicator

The status bar shows whether Rojo is:

- installed
- initialized
- running

### Plugin settings

From settings, users can:

- enable automatic Rojo downloads
- configure a custom executable path

### JSON Schema support

Files such as `default.project.json` and other `.project.json` files benefit from validation and autocompletion through the bundled schema.

## Typical Rojo project structure

A project created with this integration usually starts with a structure like this:

```text
default.project.json
src/
  client/
  server/
  shared/
```

That base configuration connects those folders to Roblox objects such as:

- `StarterPlayer`
- `StarterPlayerScripts`
- `ServerScriptService`
- `ReplicatedStorage`

## Installation

### From IntelliJ IDEA

1. Open **Settings / Preferences**
2. Go to **Plugins**
3. Search for `rojo-intellij-integration`
4. Install it and restart the IDE if needed

### Manual installation

1. Download the latest release
2. Open **Settings / Preferences**
3. Go to **Plugins** → **⚙️**
4. Select **Install Plugin from Disk...**

## Quick start

### 1. Create a new project

Open **New Project** and choose **Rojo (Roblox)**.

### 2. Open the Rojo Tool Window

Use the side panel to manage installation, initialization, and server control.

### 3. Initialize the project

If `default.project.json` does not exist yet, the plugin can generate it with the base structure.

### 4. Start Rojo

Click **Start Server** to launch `rojo serve` and sync with Roblox.

## Development

This project is built with the **IntelliJ Platform Plugin Template** and Kotlin.

### Key code locations

- `src/main/kotlin/com/github/jnegrete2005/rojointellijintegration/core/RojoModuleBuilder.kt`
- `src/main/kotlin/com/github/jnegrete2005/rojointellijintegration/ui/toolWindow/RojoToolWindowFactory.kt`
- `src/main/kotlin/com/github/jnegrete2005/rojointellijintegration/core/RojoInitService.kt`
- `src/main/kotlin/com/github/jnegrete2005/rojointellijintegration/core/RojoServerService.kt`
- `src/main/kotlin/com/github/jnegrete2005/rojointellijintegration/settings/RojoSettingsConfigurable.kt`

## Roadmap

Possible future improvements:

- a project tree view for Rojo inside the plugin
- better icons and visual states
- richer project templates
- tighter file synchronization and live updates

## Contributing

If you'd like to suggest improvements or report bugs:

1. open an issue
2. submit a pull request
3. include context, screenshots, and reproduction steps when applicable

---

Plugin based on the [IntelliJ Platform Plugin Template][template].

[template]: https://github.com/JetBrains/intellij-platform-plugin-template

<!-- Plugin description -->
Rojo integration for IntelliJ IDEA. Create Rojo/Roblox projects, initialize the base structure, control `rojo serve`, show project status, and work with Rojo JSON configuration directly from the IDE.
<!-- Plugin description end -->

