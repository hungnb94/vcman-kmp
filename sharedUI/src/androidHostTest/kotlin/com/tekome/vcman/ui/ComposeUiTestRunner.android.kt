package com.tekome.vcman.ui

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric runs offline with only the SDK 34 jar (robolectric-androidAll in
// gradle/libs.versions.toml). Changing this SDK, or adding a test on another SDK, needs that jar too.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
actual abstract class ComposeUiTestRunner
