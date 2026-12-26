package org.jetbrains.kotlinx.ktfmt.format;

import org.jetbrains.kotlin.com.intellij.lang.LanguageParserDefinitions;
import org.jetbrains.kotlin.com.intellij.lang.PsiBuilderFactory;
import org.jetbrains.kotlin.com.intellij.lang.impl.PsiBuilderFactoryImpl;
import org.jetbrains.kotlin.com.intellij.mock.MockApplication;
import org.jetbrains.kotlin.com.intellij.mock.MockProject;
import org.jetbrains.kotlin.com.intellij.openapi.Disposable;
import org.jetbrains.kotlin.com.intellij.openapi.application.ApplicationManager;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.openapi.util.text.StringUtil;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.com.intellij.psi.PsiErrorElement;
import org.jetbrains.kotlin.com.intellij.psi.SingleRootFileViewProvider;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.com.intellij.testFramework.LightVirtualFile;
import org.jetbrains.kotlin.idea.KotlinFileType;
import org.jetbrains.kotlin.idea.KotlinLanguage;
import org.jetbrains.kotlin.parsing.KotlinParserDefinition;
import org.jetbrains.kotlin.psi.KtFile;

/**
 * Replaces ktfmt's parser object. ktfmt starts the whole compiler environment, which needs files,
 * threads and reflection. Parsing one file needs only the services registered here, and this class
 * comes before ktfmt on the class path.
 */
public final class Parser {
  private Parser() {}

  /** The instance that the Kotlin code of ktfmt reads. */
  public static final Parser INSTANCE = new Parser();

  private static ParsingPsiManager manager;

  private static ParsingPsiManager manager() {
    if (manager == null) {
      Disposable disposable = Disposer.newDisposable();
      MockApplication app = new MockApplication(disposable);
      ApplicationManager.setApplication(app, disposable);
      app.registerService(PsiBuilderFactory.class, new PsiBuilderFactoryImpl());
      app.registerService(
          org.jetbrains.kotlin.com.intellij.openapi.progress.ProgressManager.class,
          new org.jetbrains.kotlin.com.intellij.openapi.progress.impl.CoreProgressManager());
      LanguageParserDefinitions.INSTANCE.addExplicitExtension(
          KotlinLanguage.INSTANCE, new KotlinParserDefinition(), disposable);
      manager = new ParsingPsiManager(new MockProject(app.getPicoContainer(), disposable));
    }
    return manager;
  }

  /**
   * Parses a file.
   *
   * @param code the source
   * @return the syntax tree
   * @throws ParseError if the source is not valid Kotlin
   */
  public KtFile parse(KotlinCode code) {
    LightVirtualFile virtualFile =
        new LightVirtualFile(
            "temp." + code.getFileType().getExtension(), KotlinFileType.INSTANCE, code.getCode());
    KtFile file =
        new KtFile(
            new SingleRootFileViewProvider(manager(), virtualFile, false, KotlinLanguage.INSTANCE) {
              @Override
              public CharSequence getContents() {
                return code.getCode();
              }
            },
            false);
    PsiElement error = PsiTreeUtil.findChildOfType(file, PsiErrorElement.class);
    if (error != null) {
      throw new ParseError(
          ((PsiErrorElement) error).getErrorDescription(),
          StringUtil.offsetToLineColumn(code.getCode(), error.getTextRange().getStartOffset()));
    }
    return file;
  }
}
