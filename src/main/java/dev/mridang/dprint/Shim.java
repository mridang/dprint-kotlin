package dev.mridang.dprint;

import java.util.ArrayList;
import org.jspecify.annotations.Nullable;

/** Stand-ins for methods that TeaVM lacks or that WebAssembly cannot run. */
public final class Shim {
  private Shim() {}

  /**
   * Clears a map view entry by entry, because TeaVM clears the whole backing map.
   *
   * @param m the m argument
   */
  public static void clearView(java.util.Map<?, ?> m) {
    for (Object k : new ArrayList<Object>(m.keySet())) {
      m.remove(k);
    }
  }

  /**
   * Collector that keeps a leading empty element, which TeaVM drops.
   *
   * @return the result
   */
  public static java.util.stream.Collector<CharSequence, ?, String> joining() {
    return joining("", "", "");
  }

  /**
   * Collector that keeps a leading empty element, which TeaVM drops.
   *
   * @param d the d argument
   * @return the result
   */
  public static java.util.stream.Collector<CharSequence, ?, String> joining(CharSequence d) {
    return joining(d, "", "");
  }

  /**
   * Collector that keeps a leading empty element, which TeaVM drops.
   *
   * @param d the d argument
   * @param prefix the prefix argument
   * @param suffix the suffix argument
   * @return the result
   */
  public static java.util.stream.Collector<CharSequence, ?, String> joining(
      CharSequence d, CharSequence prefix, CharSequence suffix) {
    return java.util.stream.Collector.of(
        () -> new ArrayList<CharSequence>(),
        (l, x) -> l.add(x),
        (a, b) -> {
          a.addAll(b);
          return a;
        },
        l -> prefix + String.join(d, l) + suffix);
  }

  /**
   * WebAssembly has one thread.
   *
   * @param runtime the runtime argument
   * @return one
   */
  public static int processors(Runtime runtime) {
    return 1;
  }

  /**
   * A set that one thread uses.
   *
   * @param <T> the element type
   * @return the set
   */
  public static <T> java.util.Set<T> newConcurrentSet() {
    return new java.util.HashSet<>();
  }

  /**
   * A map that keeps its entries, because the module has no weak references to them.
   *
   * @param <K> the key type
   * @param <V> the value type
   * @return the map
   */
  public static <K, V> java.util.concurrent.ConcurrentMap<K, V> createConcurrentWeakMap() {
    return new java.util.concurrent.ConcurrentHashMap<>();
  }

  /**
   * As {@code createConcurrentWeakMap}.
   *
   * @param <K> the key type
   * @param <V> the value type
   * @return the map
   */
  public static <K, V>
      java.util.concurrent.ConcurrentMap<K, V> createConcurrentWeakKeyWeakValueMap() {
    return new java.util.concurrent.ConcurrentHashMap<>();
  }

  /**
   * Stand-in for {@code ConcurrentHashMap.keySet(value)}.
   *
   * @param <K> the key type
   * @param <V> the value type
   * @param map the map
   * @param value the value
   * @return the keys
   */
  public static <K, V> java.util.Set<K> keySet(
      java.util.concurrent.ConcurrentHashMap<K, V> map, V value) {
    return ((java.util.Map<K, V>) map).keySet();
  }

  /**
   * Stand-in for {@code Class.getConstructor}. The PSI factory calls the constructors instead.
   *
   * @param type the class
   * @param parameters the parameter types
   * @return nothing
   */
  public static java.lang.reflect.@Nullable Constructor<?> constructor(
      Class<?> type, Class<?>[] parameters) {
    return null;
  }

  /**
   * No class of the parser is a service that registers itself by annotation.
   *
   * @param type the class
   * @param annotation the annotation
   * @return false
   */
  public static boolean isAnnotationPresent(Class<?> type, Class<?> annotation) {
    return false;
  }

  /**
   * Stand-in for {@code Math.ceil}.
   *
   * @param value the value
   * @return the smallest integer that is not less than the value
   */
  public static double ceil(double value) {
    if (Double.isNaN(value) || value >= 4503599627370496.0 || value <= -4503599627370496.0) {
      return value;
    }
    double truncated = (long) value;
    return truncated < value ? truncated + 1 : truncated;
  }

  /**
   * Stand-in for {@code Math.sqrt}.
   *
   * @param value the value
   * @return the square root
   */
  public static double sqrt(double value) {
    if (value < 0) {
      return Double.NaN;
    }
    if (value == 0 || Double.isNaN(value) || Double.isInfinite(value)) {
      return value;
    }
    double root = Double.longBitsToDouble((Double.doubleToLongBits(value) >> 1) + (1023L << 51));
    for (int i = 0; i < 6; i++) {
      root = (root + value / root) / 2;
    }
    return root;
  }

  /**
   * Stand-in for {@code Array.newInstance} for the arrays of PSI stubs.
   *
   * @param type the class
   * @param size the size
   * @return the array
   */
  public static Object stubArray(Class<?> type, int size) {
    return new org.jetbrains.kotlin.psi.KtElementImplStub<?>[size];
  }

  /**
   * The value of an IntelliJ setting. None is used while parsing a whole file.
   *
   * @param key the key
   * @return a limit that no file reaches
   */
  public static int registryInt(String key) {
    return 1000;
  }
}
