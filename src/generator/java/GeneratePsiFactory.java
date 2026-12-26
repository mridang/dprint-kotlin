import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/** Writes the PSI factory: WebAssembly has no reflection to call the constructors with. */
public final class GeneratePsiFactory {
  private GeneratePsiFactory() {}

  public static void main(String[] args) throws Exception {
    Map<String, String> classes = new TreeMap<>();
    for (String holder :
        new String[] {
          "org.jetbrains.kotlin.KtNodeTypes",
          "org.jetbrains.kotlin.KtStubBasedElementTypes",
          "org.jetbrains.kotlin.kdoc.parser.KDocElementTypes"
        }) {
      for (Field field : Class.forName(holder).getFields()) {
        if (!Modifier.isStatic(field.getModifiers())) {
          continue;
        }
        Object type = field.get(null);
        if (type == null) {
          continue;
        }
        for (Class<?> c = type.getClass(); c != null; c = c.getSuperclass()) {
          for (Field f : c.getDeclaredFields()) {
            if (f.getName().equals("myPsiFactory")
                || f.getName().equals("psiFactory")
                || f.getName().equals("byNodeConstructor")) {
              f.setAccessible(true);
              Constructor<?> constructor = (Constructor<?>) f.get(type);
              if (constructor != null) {
                classes.put(type.toString(), constructor.getDeclaringClass().getCanonicalName());
              }
            }
          }
        }
      }
    }
    StringBuilder out = new StringBuilder("package dev.mridang.dprint;\n\n");
    out.append("import org.jetbrains.kotlin.com.intellij.lang.ASTNode;\n");
    out.append("import org.jetbrains.kotlin.com.intellij.psi.PsiElement;\n\n");
    out.append("/** Generated from the element types of the Kotlin parser. */\n");
    out.append("public final class PsiFactory {\n  private PsiFactory() {}\n\n");
    out.append(
        "  /**\n   * Creates the PSI element of a node.\n   *\n   * @param type the element type\n");
    out.append("   * @param node the node\n   * @return the element\n   */\n");
    out.append("  public static PsiElement create(Object type, ASTNode node) {\n");
    out.append("    switch (type.toString()) {\n");
    classes.forEach(
        (name, cls) ->
            out.append("      case \"")
                .append(name)
                .append("\":\n        return new ")
                .append(cls)
                .append("(node);\n"));
    out.append(
        "      default:\n        throw new IllegalStateException(\"No PSI for \" + type);\n");
    out.append("    }\n  }\n}\n");
    Path file = Path.of(args[0], "dev/mridang/dprint/PsiFactory.java");
    Files.createDirectories(file.getParent());
    Files.writeString(file, out);
  }
}
