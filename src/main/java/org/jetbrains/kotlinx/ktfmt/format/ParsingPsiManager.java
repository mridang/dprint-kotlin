package org.jetbrains.kotlinx.ktfmt.format;

import org.jetbrains.kotlin.com.intellij.openapi.project.Project;
import org.jetbrains.kotlin.com.intellij.psi.impl.PsiManagerEx;

/** The PSI manager of the parser. A parse asks it only for the project. */
final class ParsingPsiManager extends PsiManagerEx {
  private final Project project;

  ParsingPsiManager(Project project) {
    this.project = project;
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.openapi.project.Project getProject() {
    return project;
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.PsiFile findFile(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0) {
    throw new UnsupportedOperationException("findFile");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.PsiFile findFile(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0,
      org.jetbrains.kotlin.com.intellij.codeInsight.multiverse.CodeInsightContext a1) {
    throw new UnsupportedOperationException("findFile");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.FileViewProvider findViewProvider(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0) {
    throw new UnsupportedOperationException("findViewProvider");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.FileViewProvider findViewProvider(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0,
      org.jetbrains.kotlin.com.intellij.codeInsight.multiverse.CodeInsightContext a1) {
    throw new UnsupportedOperationException("findViewProvider");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.PsiDirectory findDirectory(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0) {
    throw new UnsupportedOperationException("findDirectory");
  }

  @Override
  public boolean areElementsEquivalent(
      org.jetbrains.kotlin.com.intellij.psi.PsiElement a0,
      org.jetbrains.kotlin.com.intellij.psi.PsiElement a1) {
    throw new UnsupportedOperationException("areElementsEquivalent");
  }

  @Override
  public void reloadFromDisk(org.jetbrains.kotlin.com.intellij.psi.PsiFile a0) {
    throw new UnsupportedOperationException("reloadFromDisk");
  }

  @Override
  public void addPsiTreeChangeListener(
      org.jetbrains.kotlin.com.intellij.psi.PsiTreeChangeListener a0) {
    throw new UnsupportedOperationException("addPsiTreeChangeListener");
  }

  @Override
  public void addPsiTreeChangeListener(
      org.jetbrains.kotlin.com.intellij.psi.PsiTreeChangeListener a0,
      org.jetbrains.kotlin.com.intellij.openapi.Disposable a1) {
    throw new UnsupportedOperationException("addPsiTreeChangeListener");
  }

  @Override
  public void removePsiTreeChangeListener(
      org.jetbrains.kotlin.com.intellij.psi.PsiTreeChangeListener a0) {
    throw new UnsupportedOperationException("removePsiTreeChangeListener");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.util.PsiModificationTracker
      getModificationTracker() {
    throw new UnsupportedOperationException("getModificationTracker");
  }

  @Override
  public void startBatchFilesProcessingMode() {
    throw new UnsupportedOperationException("startBatchFilesProcessingMode");
  }

  @Override
  public void finishBatchFilesProcessingMode() {
    throw new UnsupportedOperationException("finishBatchFilesProcessingMode");
  }

  @Override
  public <T> T runInBatchFilesMode(
      org.jetbrains.kotlin.com.intellij.openapi.util.Computable<T> a0) {
    throw new UnsupportedOperationException("runInBatchFilesMode");
  }

  @Override
  public boolean isDisposed() {
    throw new UnsupportedOperationException("isDisposed");
  }

  @Override
  public void dropResolveCaches() {
    throw new UnsupportedOperationException("dropResolveCaches");
  }

  @Override
  public void dropPsiCaches() {
    throw new UnsupportedOperationException("dropPsiCaches");
  }

  @Override
  public boolean isInProject(org.jetbrains.kotlin.com.intellij.psi.PsiElement a0) {
    throw new UnsupportedOperationException("isInProject");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.FileViewProvider findCachedViewProvider(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0) {
    throw new UnsupportedOperationException("findCachedViewProvider");
  }

  @Override
  public boolean isBatchFilesProcessingMode() {
    throw new UnsupportedOperationException("isBatchFilesProcessingMode");
  }

  @Override
  public void setAssertOnFileLoadingFilter(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFileFilter a0,
      org.jetbrains.kotlin.com.intellij.openapi.Disposable a1) {
    throw new UnsupportedOperationException("setAssertOnFileLoadingFilter");
  }

  @Override
  public boolean isAssertOnFileLoading(
      org.jetbrains.kotlin.com.intellij.openapi.vfs.VirtualFile a0) {
    throw new UnsupportedOperationException("isAssertOnFileLoading");
  }

  @Override
  public org.jetbrains.kotlin.com.intellij.psi.impl.file.impl.FileManager getFileManager() {
    throw new UnsupportedOperationException("getFileManager");
  }

  @Override
  public void beforeChildAddition(
      org.jetbrains.kotlin.com.intellij.psi.impl.PsiTreeChangeEventImpl a0) {
    throw new UnsupportedOperationException("beforeChildAddition");
  }

  @Override
  public void beforeChildRemoval(
      org.jetbrains.kotlin.com.intellij.psi.impl.PsiTreeChangeEventImpl a0) {
    throw new UnsupportedOperationException("beforeChildRemoval");
  }

  @Override
  public void beforeChildReplacement(
      org.jetbrains.kotlin.com.intellij.psi.impl.PsiTreeChangeEventImpl a0) {
    throw new UnsupportedOperationException("beforeChildReplacement");
  }

  @Override
  public void beforeChange(boolean a0) {
    throw new UnsupportedOperationException("beforeChange");
  }

  @Override
  public void afterChange(boolean a0) {
    throw new UnsupportedOperationException("afterChange");
  }
}
