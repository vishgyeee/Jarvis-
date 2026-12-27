package com.jarvis

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application-level dependency graph entry point.
 *
 * Feature-specific bindings are added alongside their owning feature modules;
 * activities are migrated to constructor/field injection incrementally.
 */
@HiltAndroidApp
class JarvisApplication : Application()
