package dev.mridang.dprint;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ShimTest {

  @ParameterizedTest
  @ValueSource(
      doubles = {0, 1, 1.5, -1.5, 0.1, -0.1, 1e300, -1e300, Double.NaN, Double.POSITIVE_INFINITY})
  void roundsUpAsMathCeilDoes(double value) {
    // Negative zero compares unequal to zero, and no caller distinguishes them.
    assertEquals(Math.ceil(value) + 0.0, Shim.ceil(value) + 0.0);
  }

  @ParameterizedTest
  @ValueSource(
      doubles = {0, 1, 1.5, -1.5, 0.1, -0.1, 1e300, -1e300, Double.NaN, Double.POSITIVE_INFINITY})
  void takesRootsAsMathSqrtDoes(double value) {
    // Negative zero compares unequal to zero, and no caller distinguishes them.
    double expected = Math.sqrt(value);
    if (Double.isNaN(expected)) {
      assertTrue(Double.isNaN(Shim.sqrt(value)));
    } else {
      assertEquals(expected, Shim.sqrt(value), Math.ulp(expected));
    }
  }

  @Test
  void clearsOnlyTheViewOfAMap() {
    TreeMap<Integer, Integer> map = new TreeMap<>(Map.of(1, 1, 2, 2, 3, 3));
    Shim.clearView(map.tailMap(2));
    assertEquals(Map.of(1, 1), map);
  }

  @Test
  void keepsALeadingEmptyElementWhenJoining() {
    assertEquals("[,a]", Stream.of("", "a").collect(Shim.joining(",", "[", "]")));
    assertEquals(",a", Stream.of("", "a").collect(Shim.joining(",")));
    assertEquals("a", Stream.of("", "a").collect(Shim.joining()));
  }

  @Test
  void makesStubArraysOfTheCommonType() {
    Object[] array = (Object[]) Shim.stubArray(String.class, 2);
    assertArrayEquals(new Object[2], array);
  }
}
