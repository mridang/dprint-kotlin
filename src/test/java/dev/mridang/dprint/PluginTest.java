package dev.mridang.dprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dylibso.chicory.compiler.MachineFactoryCompiler;
import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.runtime.Memory;
import com.dylibso.chicory.wasm.Parser;
import com.dylibso.chicory.wasm.WasmModule;
import com.dylibso.chicory.wasm.types.ExportSection;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class PluginTest {

  private static final String[] STYLES = {"meta", "google", "kotlinlang"};
  private static final String[] ORACLE_STYLES = {
    "META_FORMAT", "GOOGLE_FORMAT", "KOTLINLANG_FORMAT"
  };

  private static Instance instance;
  private static URLClassLoader ktfmt;

  @BeforeAll
  static void load() throws IOException {
    WasmModule module = Parser.parse(new File(System.getProperty("plugin.wasm")));
    instance = Instance.builder(module).withMachineFactory(MachineFactoryCompiler::compile).build();
    for (int style = 0; style < STYLES.length; style++) {
      send("{\"plugin\":{\"style\":\"" + STYLES[style] + "\"},\"global\":{}}");
      instance.export("register_config").apply(style + 1);
    }
    // The released ktfmt, apart from the classes that this repository replaces.
    List<URL> jars = new ArrayList<>();
    for (String jar : System.getProperty("ktfmt.jar").split(File.pathSeparator, -1)) {
      jars.add(Path.of(jar).toUri().toURL());
    }
    ktfmt =
        URLClassLoader.newInstance(jars.toArray(new URL[0]), ClassLoader.getPlatformClassLoader());
  }

  private static void send(String text) {
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    int pointer = (int) instance.export("clear_shared_bytes").apply(bytes.length)[0];
    instance.memory().write(pointer, bytes);
  }

  private static String read(long length) {
    int pointer = (int) instance.export("get_shared_bytes_ptr").apply()[0];
    Memory memory = instance.memory();
    return new String(memory.readBytes(pointer, (int) length), StandardCharsets.UTF_8);
  }

  private static long format(String path, int style, String source) {
    send(path);
    instance.export("set_file_path").apply();
    send(source);
    return instance.export("format").apply(style + 1)[0];
  }

  private static String formatted() {
    return read(instance.export("get_formatted_text").apply()[0]);
  }

  /** What the released ktfmt makes of the source, or nothing if it rejects it. */
  private static List<String> released(String path, int style, String source)
      throws ReflectiveOperationException {
    String name = "org.jetbrains.kotlinx.ktfmt.format.";
    Class<?> formatter = ktfmt.loadClass(name + "Formatter");
    Class<?> options = ktfmt.loadClass(name + "FormattingOptions");
    Class<?> code = ktfmt.loadClass(name + "KotlinCode");
    Class<?> type = ktfmt.loadClass(name + "FileType");
    Method make =
        ktfmt.loadClass(name + "KotlinCodeKt").getMethod("KotlinCode", String.class, type);
    Object fileType = type.getEnumConstants()[path.endsWith(".kts") ? 1 : 0];
    try {
      Object result =
          formatter
              .getMethod("format", options, code)
              .invoke(
                  null,
                  formatter.getField(ORACLE_STYLES[style]).get(null),
                  make.invoke(null, source, fileType));
      return List.of((String) result);
    } catch (InvocationTargetException e) {
      return List.of();
    }
  }

  private static void assertMatchesKtfmt(String path, int style, String source)
      throws ReflectiveOperationException {
    List<String> expected = released(path, style, source);
    long result = format(path, style, source);
    if (expected.isEmpty()) {
      assertEquals(2, result);
    } else if (expected.get(0).equals(source)) {
      assertEquals(0, result);
    } else {
      assertEquals(1, result, () -> read(instance.export("get_error_text").apply()[0]));
      assertEquals(expected.get(0), formatted());
    }
  }

  static Stream<Arguments> ktfmtCases() throws IOException {
    Path root = Path.of(System.getProperty("ktfmt.cases"));
    List<Arguments> cases = new ArrayList<>();
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(f -> f.toString().endsWith(".input")).sorted().toList()) {
        for (int style = 0; style < STYLES.length; style++) {
          cases.add(Arguments.of(root.relativize(file).toString(), STYLES[style], style));
        }
      }
    }
    return cases.stream();
  }

  @ParameterizedTest(name = "{0} in {1} style")
  @MethodSource("ktfmtCases")
  void formatsKtfmtsOwnCasesLikeKtfmt(String file, String name, int style)
      throws IOException, ReflectiveOperationException {
    Path root = Path.of(System.getProperty("ktfmt.cases"));
    assertMatchesKtfmt("case.kt", style, Files.readString(root.resolve(file)));
  }

  static Stream<Arguments> sources() {
    return Stream.of(
        Arguments.of("A.kt", ""),
        Arguments.of("A.kt", "// only a comment\n"),
        Arguments.of("A.kt", "fun main( ){println(\"héllo 👋 日本\")}\n"),
        Arguments.of("A.kt", "class A {\r\n  val   a = 1\r\n}\r\n"),
        Arguments.of("A.kt", "/** Doc   [a]. */\nfun f(a:Int)=a\n"),
        Arguments.of("A.kt", "import b.C\nimport a.B\nfun f() = B()\n"),
        Arguments.of("a.kts", "#!/usr/bin/env kotlin\nval  a=1\nprintln( a )\n"),
        Arguments.of("a.kt", "val x = " + "(".repeat(40) + "1" + ")".repeat(40) + "\n"));
  }

  @ParameterizedTest
  @MethodSource("sources")
  void formatsLikeKtfmt(String path, String source) throws ReflectiveOperationException {
    for (int style = 0; style < STYLES.length; style++) {
      assertMatchesKtfmt(path, style, source);
    }
  }

  @Test
  void isNotAWasiCommand() {
    ExportSection exports =
        Parser.parse(new File(System.getProperty("plugin.wasm"))).exportSection();
    assertTrue(
        IntStream.range(0, exports.exportCount())
            .noneMatch(i -> "_start".equals(exports.getExport(i).name())));
  }

  @Test
  void speaksTheDprintSchemaVersionFour() {
    assertEquals(4, instance.export("dprint_plugin_version_4").apply()[0]);
  }

  @Test
  void reportsThePluginInformation() {
    long length = instance.export("get_plugin_info").apply()[0];
    assertTrue(read(length).contains("\"configKey\":\"kotlin\""));
  }

  @Test
  void matchesKotlinFiles() {
    long length = instance.export("get_config_file_matching").apply(1)[0];
    assertEquals("{\"fileExtensions\":[\"kt\",\"kts\"],\"fileNames\":[]}", read(length));
  }

  @Test
  void resolvesTheConfiguredStyle() {
    long length = instance.export("get_resolved_config").apply(2)[0];
    assertEquals("{\"style\":\"google\"}", read(length));
  }

  @Test
  void reportsSyntaxErrorsAndFormatsTheNextFile() {
    assertEquals(2, format("A.kt", 0, "class Broken {\n  fun f( {\n}\n"));
    long length = instance.export("get_error_text").apply()[0];
    assertTrue(read(length).contains("2:"));
    assertEquals(1, format("A.kt", 0, "val   a = 1\n"));
    assertEquals("val a = 1\n", formatted());
  }

  @Test
  void dropsTheByteOrderMarkAsKtfmtDoes() {
    assertEquals(1, format("A.kt", 0, "\uFEFFval a = 1\n"));
    assertEquals("val a = 1\n", formatted());
  }

  @Test
  void keepsWorkingAfterManyFilesInOneInstance() {
    // TeaVM's weak references made the collector read invalid memory within twelve thousand files.
    for (int i = 0; i < 20_000; i++) {
      assertEquals(1, format("A.kt", 0, "fun f( a:Int)=a\n"), "file " + i);
    }
  }

  @Test
  void keepsTheStyleOfEachConfiguration() {
    long length = instance.export("get_resolved_config").apply(3)[0];
    assertEquals("{\"style\":\"kotlinlang\"}", read(length));
  }

  @Test
  void diagnosesAnUnknownStyle() {
    send("{\"plugin\":{\"style\":\"android\"},\"global\":{}}");
    instance.export("register_config").apply(9);
    long length = instance.export("get_config_diagnostics").apply(9)[0];
    assertTrue(read(length).contains("\"propertyName\":\"style\""));
    instance.export("release_config").apply(9);
  }

  @Test
  void acceptsAKnownStyle() {
    long length = instance.export("get_config_diagnostics").apply(3)[0];
    assertEquals("[]", read(length));
  }

  @Test
  void leavesFormattedSourceUnchanged() {
    assertEquals(0, format("A.kt", 0, "val a = 1\n"));
  }
}
