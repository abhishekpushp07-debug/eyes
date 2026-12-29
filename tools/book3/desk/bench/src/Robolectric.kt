package org.robolectric

/** Only the name: a test whose sole tie to Android is its runner is a plain test here. */
public class RobolectricTestRunner(type: Class<*>) : org.junit.runners.BlockJUnit4ClassRunner(type)
