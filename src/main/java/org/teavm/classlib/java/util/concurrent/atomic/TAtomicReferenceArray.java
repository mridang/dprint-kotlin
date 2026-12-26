package org.teavm.classlib.java.util.concurrent.atomic;

/**
 * {@code AtomicReferenceArray}, which TeaVM lacks. Wasm has one thread.
 *
 * @param <E> the element type
 */
public class TAtomicReferenceArray<E> {
  private final Object[] values;

  /**
   * Creates an instance.
   *
   * @param length the length argument
   */
  public TAtomicReferenceArray(int length) {
    values = new Object[length];
  }

  /**
   * As in the JDK.
   *
   * @return the result
   */
  public int length() {
    return values.length;
  }

  /**
   * As in the JDK.
   *
   * @param i the i argument
   * @return the result
   */
  @SuppressWarnings("unchecked")
  public E get(int i) {
    return (E) values[i];
  }

  /**
   * As in the JDK.
   *
   * @param i the i argument
   * @param value the value argument
   */
  public void set(int i, E value) {
    values[i] = value;
  }

  /**
   * As in the JDK.
   *
   * @param i the i argument
   * @param value the value argument
   */
  public void lazySet(int i, E value) {
    values[i] = value;
  }

  /**
   * As in the JDK.
   *
   * @param i the i argument
   * @param value the value argument
   * @return the result
   */
  public E getAndSet(int i, E value) {
    E old = get(i);
    values[i] = value;
    return old;
  }

  /**
   * As in the JDK.
   *
   * @param i the i argument
   * @param expected the expected argument
   * @param value the value argument
   * @return the result
   */
  public boolean compareAndSet(int i, E expected, E value) {
    if (values[i] != expected) {
      return false;
    }
    values[i] = value;
    return true;
  }
}
