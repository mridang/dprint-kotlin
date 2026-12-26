import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes {@code dev.mridang.dprint.PsiFactory}. The Kotlin parser creates the PSI element of a
 * syntax node by reflection, which WebAssembly does not have. Each element type holds the
 * constructor it would call, so this reads them all and writes the calls as code. Usage:
 * GeneratePsiFactory outputDirectory.
 */
public final class GeneratePsiFactory {
  private static final String[] ELEMENT_TYPES = {
    "org.jetbrains.kotlin.KtNodeTypes",
    "org.jetbrains.kotlin.KtStubBasedElementTypes",
    "org.jetbrains.kotlin.kdoc.parser.KDocElementTypes"
  };

  private GeneratePsiFactory() {}

  public static void main(String[] args) throws ReflectiveOperationException, IOException {
    Map<String, ClassName> classes = new LinkedHashMap<>();
    for (String holder : ELEMENT_TYPES) {
      for (Field field : Class.forName(holder).getFields()) {
        if (Modifier.isStatic(field.getModifiers())) {
          Object type = field.get(null);
          Constructor<?> constructor = type == null ? null : constructorOf(type);
          if (constructor != null) {
            classes.put(type.toString(), ClassName.get(constructor.getDeclaringClass()));
          }
        }
      }
    }
    write(classes).writeTo(Path.of(args[0]));
  }

  private static Constructor<?> constructorOf(Object type) throws IllegalAccessException {
    for (Class<?> c = type.getClass(); c != null; c = c.getSuperclass()) {
      for (Field field : c.getDeclaredFields()) {
        if (field.getName().equals("myPsiFactory")
            || field.getName().equals("psiFactory")
            || field.getName().equals("byNodeConstructor")) {
          field.setAccessible(true);
          if (field.get(type) instanceof Constructor<?> constructor) {
            return constructor;
          }
        }
      }
    }
    return null;
  }

  private static JavaFile write(Map<String, ClassName> classes) {
    ClassName node = ClassName.get("org.jetbrains.kotlin.com.intellij.lang", "ASTNode");
    ClassName element = ClassName.get("org.jetbrains.kotlin.com.intellij.psi", "PsiElement");
    CodeBlock.Builder body = CodeBlock.builder().beginControlFlow("switch (type.toString())");
    classes.forEach(
        (name, type) ->
            body.add("case $S:\n", name)
                .indent()
                .addStatement("return new $T(node)", type)
                .unindent());
    body.add("default:\n")
        .indent()
        .addStatement("throw new $T($S + type)", IllegalStateException.class, "No PSI for ")
        .unindent()
        .endControlFlow();
    MethodSpec create =
        MethodSpec.methodBuilder("create")
            .addJavadoc("Creates the PSI element of a node.\n\n")
            .addJavadoc("@param type the element type\n@param node the node\n@return the element\n")
            .addModifiers(
                javax.lang.model.element.Modifier.PUBLIC, javax.lang.model.element.Modifier.STATIC)
            .returns(element)
            .addParameter(TypeName.OBJECT, "type")
            .addParameter(node, "node")
            .addCode(body.build())
            .build();
    TypeSpec factory =
        TypeSpec.classBuilder("PsiFactory")
            .addJavadoc("Creates PSI elements without reflection.\n")
            .addModifiers(
                javax.lang.model.element.Modifier.PUBLIC, javax.lang.model.element.Modifier.FINAL)
            .addMethod(
                MethodSpec.constructorBuilder()
                    .addModifiers(javax.lang.model.element.Modifier.PRIVATE)
                    .build())
            .addMethod(create)
            .build();
    return JavaFile.builder("dev.mridang.dprint", factory).build();
  }
}
