# dprint-kotlin

dprint-kotlin is a [dprint](https://dprint.dev) plugin that formats Kotlin code with [ktfmt](https://github.com/facebook/ktfmt).

The plugin is a WebAssembly file built from the released ktfmt. It formats exactly like `ktfmt`. The machine that runs it needs no Java runtime.

## Usage

Add the plugin to your dprint configuration.

```json
{
  "$schema": "https://dprint.dev/schemas/v0.json",
  "plugins": [
    "https://github.com/mridang/dprint-kotlin/releases/download/v1.0.2/kotlin.wasm"
  ],
  "includes": ["**/*.{kt,kts}"]
}
```

```bash
dprint fmt
```

The plugin removes unused imports, sorts the rest and manages trailing commas, like `ktfmt` does. It does not read `.editorconfig` files.

## Configuration

Set `style` in the `kotlin` section to `meta`, `google` or `kotlinlang`. These match the `--meta-style`, `--google-style` and `--kotlinlang-style` flags of `ktfmt`. The default style is `meta`.

```json
{
  "kotlin": {
    "style": "kotlinlang"
  }
}
```

## Building

The build needs JDK 21, which `devbox shell` installs. Gradle downloads the pinned Binaryen itself. `./gradlew wasm` writes `build/kotlin.wasm`.

```bash
./gradlew wasm
./gradlew check
```

ktfmt 0.65.1 comes from Maven Central. ktfmt reads Kotlin with the parser of the Kotlin compiler, which needs files, threads and reflection that WebAssembly does not have. `src/main/java` replaces ktfmt's parser setup, and `src/generator` writes the code that stands in for the reflection. The Wasm is built with TeaVM 0.12.3, the last release with a plain linear-memory WebAssembly backend. `src/teavmPlugin` is a TeaVM compiler plugin that redirects the JDK calls that TeaVM lacks and removes the IDE services that parsing does not need. The tests format ktfmt's own test cases with both the Wasm and the released ktfmt, and compare the results.

## License

Apache License 2.0.
