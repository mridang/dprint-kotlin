package org.teavm.classlib.java.util.concurrent;

import java.util.ArrayDeque;
import java.util.Collection;

/**
 * {@code ConcurrentLinkedQueue}, which TeaVM lacks. Wasm has one thread.
 *
 * @param <E> the element type
 */
public class TConcurrentLinkedQueue<E> extends ArrayDeque<E> {
  /** Creates an instance. */
  public TConcurrentLinkedQueue() {}

  /**
   * Creates an instance.
   *
   * @param other the other argument
   */
  public TConcurrentLinkedQueue(Collection<? extends E> other) {
    super(other);
  }
}
