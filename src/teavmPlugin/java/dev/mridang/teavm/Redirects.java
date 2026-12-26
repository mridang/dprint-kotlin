package dev.mridang.teavm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.teavm.model.BasicBlock;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.ElementModifier;
import org.teavm.model.FieldReference;
import org.teavm.model.Instruction;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodHolder;
import org.teavm.model.MethodReference;
import org.teavm.model.Program;
import org.teavm.model.ValueType;
import org.teavm.model.Variable;
import org.teavm.model.instructions.ConstructInstruction;
import org.teavm.model.instructions.DoubleConstantInstruction;
import org.teavm.model.instructions.ExitInstruction;
import org.teavm.model.instructions.FloatConstantInstruction;
import org.teavm.model.instructions.GetFieldInstruction;
import org.teavm.model.instructions.IntegerConstantInstruction;
import org.teavm.model.instructions.InvocationType;
import org.teavm.model.instructions.InvokeInstruction;
import org.teavm.model.instructions.LongConstantInstruction;
import org.teavm.model.instructions.MonitorEnterInstruction;
import org.teavm.model.instructions.MonitorExitInstruction;
import org.teavm.model.instructions.NullConstantInstruction;
import org.teavm.model.instructions.PutFieldInstruction;
import org.teavm.model.instructions.StringConstantInstruction;
import org.teavm.vm.spi.TeaVMHost;
import org.teavm.vm.spi.TeaVMPlugin;

/**
 * A TeaVM compiler plugin that adapts the classes TeaVM compiles. ktfmt reads Kotlin with the
 * parser of the Kotlin compiler, which carries parts of IntelliJ. This plugin redirects the JDK
 * calls that TeaVM's class library lacks to the plugin's {@code Shim}, empties the IDE services
 * that parsing does not need, and replaces reflection, which WebAssembly does not have.
 */
public final class Redirects implements TeaVMPlugin, ClassHolderTransformer {
  private static final String SHIM = "dev.mridang.dprint.Shim";
  private static final String FACTORY = "dev.mridang.dprint.PsiFactory";
  private static final String WEAK = "java.lang.ref.WeakReference";
  private static final String STRONG = "dev.mridang.dprint.StrongReference";
  private static final String KOTLIN = "org.jetbrains.kotlin.";
  private static final String IJ = KOTLIN + "com.intellij.";
  private static final String STUB_TYPE = KOTLIN + "psi.stubs.elements.KtStubElementType";

  /** The regular expression engine of TeaVM has no {@code \\R}. */
  private static final String ANY_LINE_BREAK = "(?:\\r\\n|[\\n\\x0B\\f\\r\\x85\\u2028\\u2029])";

  /** Calls that wait for another thread. There is none, so they are dropped. */
  private static final Set<String> WAITS =
      Set.of("java.lang.Thread.sleep", "java.lang.Thread.join", "java.lang.Object.wait");

  /** Methods that are emptied: they return nothing, zero or null. */
  private static final Set<String> EMPTIED =
      Set.of(
          // Threads, read locks and progress of the IDE.
          IJ + "concurrency.ThreadContext.checkContextInstalled",
          IJ + "concurrency.ThreadContext.currentThreadContextOrNull",
          IJ + "diagnostic.ThreadDumper.dumpThreadsToString",
          IJ + "util.concurrency.ThreadingAssertions.softAssertReadAccess",
          IJ + "util.DebugAttachDetectorArgs.<clinit>",
          // Checks and events for edits to files, which are never edited.
          IJ + "openapi.vfs.DeprecatedVirtualFileSystem.startEventPropagation",
          IJ + "psi.impl.CheckUtil.checkWritable",
          IJ + "psi.LanguageSubstitutors.requestReparsing",
          IJ + "util.AstLoadingFilter.assertTreeLoadingAllowed",
          IJ + "openapi.util.text.StringUtil.assertValidSeparators",
          IJ + "openapi.fileTypes.CharsetUtil.extractCharsetFromFileContent",
          IJ + "openapi.diagnostic.Attachment.getBytes",
          IJ + "openapi.util.objectTree.ThrowableInterner.<clinit>",
          // Stub indexes, which only an IDE builds.
          IJ + "psi.impl.source.FileTrees.switchToSpineRefs",
          IJ + "psi.impl.source.PsiFileImpl.getStubDescriptor",
          IJ + "psi.impl.source.PsiFileImpl.rebuildStub",
          IJ + "psi.tree.IElementType.checkSizeDoesNotExceedLimit",
          IJ + "psi.tree.IStubFileElementType.hasNonTrivialExternalId",
          // Settings, which have no file to come from.
          IJ + "openapi.util.registry.Registry.<init>",
          IJ + "openapi.util.registry.Registry.is",
          IJ + "openapi.util.registry.Registry$Companion.loadFromBundledConfig",
          // Reflection and JDK internals.
          IJ + "util.ReflectionUtil.<clinit>",
          IJ
              + "util.pico.CachingConstructorInjectionComponentAdapter"
              + ".getGreediestSatisfiableConstructor",
          "com.google.common.base.Throwables.getJLA",
          "com.google.common.base.Throwables.getGetMethod",
          "com.google.common.base.Throwables.getSizeMethod",
          "jdk.internal.reflect.Reflection.<clinit>",
          "kotlin.internal.PlatformImplementations.addSuppressed",
          "kotlinx.coroutines.internal.StackTraceRecoveryKt.<clinit>",
          "sun.misc.Unsafe.<clinit>");

  private static final Map<String, String> CALLS = new HashMap<>();

  static {
    redirectCall(
        "java.lang.Class",
        "getConstructor([Ljava/lang/Class;)Ljava/lang/reflect/Constructor;",
        "constructor(Ljava/lang/Class;[Ljava/lang/Class;)Ljava/lang/reflect/Constructor;");
    redirectCall(
        "java.lang.Class",
        "isAnnotationPresent(Ljava/lang/Class;)Z",
        "isAnnotationPresent(Ljava/lang/Class;Ljava/lang/Class;)Z");
    redirectCall("java.lang.Runtime", "availableProcessors()I", "processors(Ljava/lang/Runtime;)I");
    redirectCall(
        "java.util.concurrent.ConcurrentHashMap",
        "newKeySet()Ljava/util/concurrent/ConcurrentHashMap$KeySetView;",
        "newConcurrentSet()Ljava/util/Set;");
    redirectCall(
        "java.util.concurrent.ConcurrentHashMap",
        "keySet(Ljava/lang/Object;)Ljava/util/concurrent/ConcurrentHashMap$KeySetView;",
        "keySet(Ljava/util/concurrent/ConcurrentHashMap;Ljava/lang/Object;)Ljava/util/Set;");
    redirectCall(
        IJ + "openapi.util.registry.Registry",
        "intValue(Ljava/lang/String;)I",
        "registryInt(Ljava/lang/String;)I");
    redirectStatic(IJ + "util.containers.ContainerUtil", "newConcurrentSet()Ljava/util/Set;");
    redirectStatic(
        IJ + "util.containers.CollectionFactory",
        "createConcurrentWeakMap()Ljava/util/concurrent/ConcurrentMap;");
    redirectStatic(
        IJ + "util.containers.CollectionFactory",
        "createConcurrentWeakKeyWeakValueMap()Ljava/util/concurrent/ConcurrentMap;");
    redirectStatic("java.util.stream.Collectors", "joining()Ljava/util/stream/Collector;");
    redirectStatic(
        "java.util.stream.Collectors",
        "joining(Ljava/lang/CharSequence;)Ljava/util/stream/Collector;");
    redirectStatic(
        "java.util.stream.Collectors",
        "joining(Ljava/lang/CharSequence;Ljava/lang/CharSequence;Ljava/lang/CharSequence;)"
            + "Ljava/util/stream/Collector;");
    redirectCall("java.util.SortedMap", "clear()V", "clearView(Ljava/util/Map;)V");
    redirectCall("java.util.NavigableMap", "clear()V", "clearView(Ljava/util/Map;)V");
  }

  private static void redirectCall(String owner, String method, String shimMethod) {
    CALLS.put(owner + "." + method, shimMethod);
  }

  private static void redirectStatic(String owner, String method) {
    redirectCall(owner, method, method);
  }

  @Override
  public void install(TeaVMHost host) {
    host.add(this);
  }

  @Override
  public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
    String owner = cls.getName();
    if (WEAK.equals(cls.getParent())) {
      cls.setParent(STRONG);
    }
    for (MethodHolder method : cls.getMethods()) {
      useStrongReferences(method);
      removeThreading(method);
      if (owner.equals("java.lang.Math")
          && (method.getName().equals("ceil") || method.getName().equals("sqrt"))) {
        // TeaVM imports these from the host, and dprint supplies no imports.
        implementInShim(method);
      }
    }
    if (owner.equals(SHIM)
        || owner.equals(FACTORY)
        || owner.startsWith("java.")
        || owner.startsWith("org.teavm.")) {
      return;
    }
    for (MethodHolder method : cls.getMethods()) {
      transformMethod(owner, method);
    }
  }

  /**
   * Removes locks and waits, which TeaVM would turn into coroutines that it cannot compile here,
   * and rewrites the line break pattern.
   */
  private static void removeThreading(MethodHolder method) {
    method.getModifiers().remove(ElementModifier.SYNCHRONIZED);
    Program program = method.getProgram();
    if (program == null) {
      return;
    }
    for (BasicBlock block : program.getBasicBlocks()) {
      Instruction next = block.getFirstInstruction();
      while (next != null) {
        Instruction instruction = next;
        next = instruction.getNext();
        if (instruction instanceof MonitorEnterInstruction
            || instruction instanceof MonitorExitInstruction
            || (instruction instanceof InvokeInstruction invoke
                && WAITS.contains(
                    invoke.getMethod().getClassName() + "." + invoke.getMethod().getName()))) {
          instruction.delete();
        } else if (instruction instanceof StringConstantInstruction constant
            && constant.getConstant().contains("\\R")) {
          constant.setConstant(constant.getConstant().replace("\\R", ANY_LINE_BREAK));
        }
      }
    }
  }

  /** Creates and calls {@code StrongReference} where the code names {@code WeakReference}. */
  private static void useStrongReferences(MethodHolder method) {
    Program program = method.getProgram();
    if (program == null) {
      return;
    }
    for (BasicBlock block : program.getBasicBlocks()) {
      for (Instruction instruction : block) {
        if (instruction instanceof ConstructInstruction construct
            && WEAK.equals(construct.getType())) {
          construct.setType(STRONG);
        } else if (instruction instanceof InvokeInstruction invoke
            && WEAK.equals(invoke.getMethod().getClassName())) {
          invoke.setMethod(new MethodReference(STRONG, invoke.getMethod().getDescriptor()));
        }
      }
    }
  }

  private static void transformMethod(String owner, MethodHolder method) {
    String name = method.getName();
    if (EMPTIED.contains(owner + "." + name)) {
      stub(method);
    } else if (createsPsi(owner, name)) {
      createWithFactory(method);
    } else if (owner.equals(KOTLIN + "KotlinElementTypeProvider$Companion")
        && name.startsWith("instance_delegate$lambda")) {
      returnInstance(method, KOTLIN + "psi.impl.KotlinElementTypeProviderImpl");
    } else if (owner.equals("kotlinx.coroutines.internal.FastServiceLoader")
        && name.startsWith("loadProviders")) {
      returnNew(method, "java.util.ArrayList");
    } else if (owner.equals(IJ + "openapi.application.ModalityState") && name.equals("<clinit>")) {
      createNonModalState(method, owner);
    } else {
      Program program = method.getProgram();
      if (program == null) {
        return;
      }
      if (owner.equals(STUB_TYPE)) {
        useCommonArrayType(program);
      }
      redirect(program);
    }
  }

  private static boolean createsPsi(String owner, String name) {
    if (owner.equals(STUB_TYPE)) {
      return name.equals("createPsiFromAst");
    }
    return name.equals("createPsi")
        && (owner.equals(KOTLIN + "KtNodeType")
            || owner.equals(KOTLIN + "kdoc.parser.KDocElementType"));
  }

  /** An array of a class that is only known at run time cannot be cast here. */
  private static void useCommonArrayType(Program program) {
    for (BasicBlock block : program.getBasicBlocks()) {
      for (Instruction instruction : block) {
        if (instruction instanceof InvokeInstruction invoke
            && invoke.getMethod().getClassName().equals("java.lang.reflect.Array")) {
          invoke.setMethod(
              new MethodReference(
                  SHIM, MethodDescriptor.parse("stubArray(Ljava/lang/Class;I)Ljava/lang/Object;")));
        }
      }
    }
  }

  private static void redirect(Program program) {
    for (BasicBlock block : program.getBasicBlocks()) {
      for (Instruction instruction : block) {
        if (instruction instanceof InvokeInstruction invoke) {
          redirect(invoke);
        }
      }
    }
  }

  private static void redirect(InvokeInstruction invoke) {
    MethodReference target = invoke.getMethod();
    String shimMethod = CALLS.get(target.getClassName() + "." + target.getDescriptor());
    if (shimMethod == null) {
      return;
    }
    List<Variable> arguments = new ArrayList<>();
    Variable instance = invoke.getInstance();
    if (instance != null) {
      arguments.add(instance);
    }
    arguments.addAll(invoke.getArguments());
    invoke.setInstance(null);
    invoke.setType(InvocationType.SPECIAL);
    invoke.setArguments(arguments.toArray(new Variable[0]));
    invoke.setMethod(new MethodReference(SHIM, MethodDescriptor.parse(shimMethod)));
  }

  /** Replaces the body of a method with an empty one and returns its only block. */
  private static BasicBlock newBody(MethodHolder method) {
    Program program = new Program();
    for (int i = 0; i <= method.parameterCount(); i++) {
      program.createVariable();
    }
    BasicBlock block = program.createBasicBlock();
    method.getModifiers().remove(ElementModifier.NATIVE);
    method.setProgram(program);
    return block;
  }

  private static void returnValue(BasicBlock block, Variable value) {
    ExitInstruction exit = new ExitInstruction();
    exit.setValueToReturn(value);
    block.add(exit);
  }

  private static void stub(MethodHolder method) {
    if (method.hasModifier(ElementModifier.ABSTRACT)) {
      return;
    }
    BasicBlock block = newBody(method);
    ValueType result = method.getResultType();
    if (result == ValueType.VOID) {
      block.add(new ExitInstruction());
      return;
    }
    Variable value = block.getProgram().createVariable();
    block.add(zero(result, value));
    returnValue(block, value);
  }

  private static Instruction zero(ValueType type, Variable receiver) {
    if (type == ValueType.LONG) {
      LongConstantInstruction constant = new LongConstantInstruction();
      constant.setReceiver(receiver);
      return constant;
    }
    if (type == ValueType.FLOAT) {
      FloatConstantInstruction constant = new FloatConstantInstruction();
      constant.setReceiver(receiver);
      return constant;
    }
    if (type == ValueType.DOUBLE) {
      DoubleConstantInstruction constant = new DoubleConstantInstruction();
      constant.setReceiver(receiver);
      return constant;
    }
    if (type instanceof ValueType.Primitive) {
      IntegerConstantInstruction constant = new IntegerConstantInstruction();
      constant.setReceiver(receiver);
      return constant;
    }
    NullConstantInstruction constant = new NullConstantInstruction();
    constant.setReceiver(receiver);
    return constant;
  }

  private static void returnInstance(MethodHolder method, String type) {
    BasicBlock block = newBody(method);
    Variable value = block.getProgram().createVariable();
    GetFieldInstruction get = new GetFieldInstruction();
    get.setField(new FieldReference(type, "INSTANCE"));
    get.setFieldType(ValueType.object(type));
    get.setReceiver(value);
    block.add(get);
    returnValue(block, value);
  }

  private static void returnNew(MethodHolder method, String type) {
    BasicBlock block = newBody(method);
    Variable value = block.getProgram().createVariable();
    ConstructInstruction construct = new ConstructInstruction();
    construct.setType(type);
    construct.setReceiver(value);
    block.add(construct);
    InvokeInstruction initialize = new InvokeInstruction();
    initialize.setType(InvocationType.SPECIAL);
    initialize.setInstance(value);
    initialize.setMethod(new MethodReference(type, "<init>", ValueType.VOID));
    block.add(initialize);
    returnValue(block, value);
  }

  private static void createWithFactory(MethodHolder method) {
    BasicBlock block = newBody(method);
    Variable value = block.getProgram().createVariable();
    InvokeInstruction invoke = new InvokeInstruction();
    invoke.setType(InvocationType.SPECIAL);
    invoke.setMethod(
        new MethodReference(
            FACTORY,
            MethodDescriptor.parse(
                "create(Ljava/lang/Object;Lorg/jetbrains/kotlin/com/intellij/lang/ASTNode;)"
                    + "Lorg/jetbrains/kotlin/com/intellij/psi/PsiElement;")));
    invoke.setArguments(block.getProgram().variableAt(0), block.getProgram().variableAt(1));
    invoke.setReceiver(value);
    block.add(invoke);
    returnValue(block, value);
  }

  private static void createNonModalState(MethodHolder method, String owner) {
    BasicBlock block = newBody(method);
    Variable value = block.getProgram().createVariable();
    String type = IJ + "openapi.application.impl.ModalityStateEx";
    ConstructInstruction construct = new ConstructInstruction();
    construct.setType(type);
    construct.setReceiver(value);
    block.add(construct);
    InvokeInstruction initialize = new InvokeInstruction();
    initialize.setType(InvocationType.SPECIAL);
    initialize.setInstance(value);
    initialize.setMethod(new MethodReference(type, "<init>", ValueType.VOID));
    block.add(initialize);
    PutFieldInstruction put = new PutFieldInstruction();
    put.setField(new FieldReference(owner, "NON_MODAL"));
    put.setFieldType(ValueType.object(owner));
    put.setValue(value);
    block.add(put);
    block.add(new ExitInstruction());
  }

  /** Gives a method that TeaVM imports from the host a body that calls the shim. */
  private static void implementInShim(MethodHolder method) {
    method.getAnnotations().remove("org.teavm.interop.Import");
    method.getModifiers().remove(ElementModifier.NATIVE);
    Program program = new Program();
    program.createVariable();
    Variable argument = program.createVariable();
    Variable value = program.createVariable();
    InvokeInstruction invoke = new InvokeInstruction();
    invoke.setType(InvocationType.SPECIAL);
    invoke.setMethod(new MethodReference(SHIM, MethodDescriptor.parse(method.getName() + "(D)D")));
    invoke.setArguments(argument);
    invoke.setReceiver(value);
    ExitInstruction exit = new ExitInstruction();
    exit.setValueToReturn(value);
    BasicBlock block = program.createBasicBlock();
    block.add(invoke);
    block.add(exit);
    method.setProgram(program);
  }
}
