# Stage

Empty stand-ins for the few names of `androidx.test:monitor` that Robolectric mentions. That library lies only on dl.google.com, which this
computer cannot reach; everything else of Robolectric comes from Maven Central. They let the tests of `:platform` run for real against
Android's own classes. They are part of the lane alone and never reach the app or its tests.
