package dev.mridang.dprint;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.kotlinx.ktfmt.format.FileType;
import org.jetbrains.kotlinx.ktfmt.format.Formatter;
import org.jetbrains.kotlinx.ktfmt.format.FormattingOptions;
import org.jetbrains.kotlinx.ktfmt.format.KotlinCodeKt;
import org.jspecify.annotations.Nullable;
import org.teavm.interop.Address;
import org.teavm.interop.Export;

/** dprint Wasm plugin, schema version 4. Wasm is single threaded, so the state is static. */
public final class Plugin {
  private static byte[] shared = new byte[0];
  private static final Map<Integer, String> STYLES = new HashMap<>();
  private static final Pattern STYLE =
      Pattern.compile("\\\"style\\\"\\s*:\\s*\\\"([^\\\"\\\\]*)\\\"");
  private static FileType fileType = FileType.REGULAR;
  private static byte[] formatted = new byte[0];
  private static byte[] errorText = new byte[0];

  private Plugin() {}

  /**
   * Entry point required by TeaVM; dprint calls the exported functions instead.
   *
   * @param args unused
   */
  public static void main(String[] args) {}

  private static int put(byte[] bytes) {
    shared = bytes;
    return bytes.length;
  }

  private static int put(String text) {
    return put(text.getBytes(StandardCharsets.UTF_8));
  }

  private static String text() {
    return new String(shared, StandardCharsets.UTF_8);
  }

  private static String style(int id) {
    String style = STYLES.get(id);
    return style == null ? "meta" : style;
  }

  private static @Nullable FormattingOptions options(String style) {
    switch (style) {
      case "meta":
        return Formatter.META_FORMAT;
      case "google":
        return Formatter.GOOGLE_FORMAT;
      case "kotlinlang":
        return Formatter.KOTLINLANG_FORMAT;
      default:
        return null;
    }
  }

  /**
   * Exported to dprint as {@code dprint_plugin_version_4}.
   *
   * @return the result
   */
  @Export(name = "dprint_plugin_version_4")
  public static int dprintPluginVersion4() {
    return 4;
  }

  /**
   * Exported to dprint as {@code get_shared_bytes_ptr}.
   *
   * @return the result
   */
  @Export(name = "get_shared_bytes_ptr")
  public static int getSharedBytesPtr() {
    return Address.ofData(shared).toInt();
  }

  /**
   * Exported to dprint as {@code clear_shared_bytes}.
   *
   * @param size the size argument
   * @return the result
   */
  @Export(name = "clear_shared_bytes")
  public static int clearSharedBytes(int size) {
    shared = new byte[size];
    return getSharedBytesPtr();
  }

  /**
   * Exported to dprint as {@code get_plugin_info}.
   *
   * @return the result
   */
  @Export(name = "get_plugin_info")
  public static int getPluginInfo() {
    return put(
        "{\"name\":\"dprint-plugin-kotlin\",\"version\":\""
            + PluginVersion.VERSION
            + "\",\"configKey\":\"kotlin\","
            + "\"helpUrl\":\"https://github.com/mridang/dprint-kotlin\","
            + "\"configSchemaUrl\":\"\",\"supportsRangeFormatting\":false}");
  }

  /**
   * Exported to dprint as {@code get_license_text}.
   *
   * @return the result
   */
  @Export(name = "get_license_text")
  public static int getLicenseText() {
    return put(
        "Apache License 2.0. Includes ktfmt, google-java-format and parts of the Kotlin compiler.");
  }

  /**
   * Exported to dprint as {@code register_config}.
   *
   * @param id the id argument
   */
  @Export(name = "register_config")
  public static void registerConfig(int id) {
    Matcher style = STYLE.matcher(text());
    STYLES.put(id, style.find() ? style.group(1) : "meta");
  }

  /**
   * Exported to dprint as {@code release_config}.
   *
   * @param id the id argument
   */
  @Export(name = "release_config")
  public static void releaseConfig(int id) {
    STYLES.remove(id);
  }

  /**
   * Exported to dprint as {@code get_config_diagnostics}.
   *
   * @param id the id argument
   * @return the result
   */
  @Export(name = "get_config_diagnostics")
  public static int getConfigDiagnostics(int id) {
    if (options(style(id)) != null) {
      return put("[]");
    }
    return put(
        "[{\"propertyName\":\"style\",\"message\":"
            + "\"Expected one of meta, google or kotlinlang.\"}]");
  }

  /**
   * Exported to dprint as {@code get_resolved_config}.
   *
   * @param id the id argument
   * @return the result
   */
  @Export(name = "get_resolved_config")
  public static int getResolvedConfig(int id) {
    return put("{\"style\":\"" + style(id) + "\"}");
  }

  /**
   * Exported to dprint as {@code get_config_file_matching}.
   *
   * @param id the id argument
   * @return the result
   */
  @Export(name = "get_config_file_matching")
  public static int getConfigFileMatching(int id) {
    return put("{\"fileExtensions\":[\"kt\",\"kts\"],\"fileNames\":[]}");
  }

  /** Exported to dprint as {@code set_override_config}. */
  @Export(name = "set_override_config")
  public static void setOverrideConfig() {}

  /** Exported to dprint as {@code set_file_path}. */
  @Export(name = "set_file_path")
  public static void setFilePath() {
    fileType = text().endsWith(".kts") ? FileType.SCRIPT : FileType.REGULAR;
  }

  /**
   * Exported to dprint as {@code format}.
   *
   * @param id the id argument
   * @return the result
   */
  @Export(name = "format")
  public static int format(int id) {
    String source = text();
    try {
      FormattingOptions options = options(style(id));
      if (options == null) {
        options = Formatter.META_FORMAT;
      }
      // ktfmt's command line drops a byte order mark as it reads a file.
      String code = source.startsWith("\uFEFF") ? source.substring(1) : source;
      String result = Formatter.format(options, KotlinCodeKt.KotlinCode(code, fileType), null);
      if (result.equals(source)) {
        return 0;
      }
      formatted = result.getBytes(StandardCharsets.UTF_8);
      return 1;
    } catch (Throwable e) {
      String msg = e.getMessage() != null ? e.getMessage() : String.valueOf(e);
      errorText = msg.getBytes(StandardCharsets.UTF_8);
      return 2;
    }
  }

  /**
   * Exported to dprint as {@code get_formatted_text}.
   *
   * @return the result
   */
  @Export(name = "get_formatted_text")
  public static int getFormattedText() {
    return put(formatted);
  }

  /**
   * Exported to dprint as {@code get_error_text}.
   *
   * @return the result
   */
  @Export(name = "get_error_text")
  public static int getErrorText() {
    return put(errorText);
  }
}
