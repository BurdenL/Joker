package com.jerryteam.jokerbox.buildlogic;

import com.android.build.api.dsl.ApplicationExtension;
import org.gradle.api.Plugin;
import org.gradle.api.Project;

public final class JokerAndroidApplicationComposePlugin implements Plugin<Project> {

    @Override
    public void apply(Project target) {
        target.getPluginManager().apply("com.android.application");
        target.getPluginManager().apply("org.jetbrains.kotlin.plugin.compose");

        ApplicationExtension android = target.getExtensions().getByType(ApplicationExtension.class);
        android.setCompileSdk(JokerAndroidDefaults.COMPILE_SDK);
        android.getDefaultConfig().setMinSdk(JokerAndroidDefaults.MIN_SDK);
        android.getDefaultConfig().setTargetSdk(JokerAndroidDefaults.TARGET_SDK);
        android.getCompileOptions().setSourceCompatibility(JokerAndroidDefaults.JAVA_VERSION);
        android.getCompileOptions().setTargetCompatibility(JokerAndroidDefaults.JAVA_VERSION);
        android.getBuildFeatures().setCompose(Boolean.TRUE);

        JokerAndroidDefaults.addComposeCoreDependencies(target);
    }
}
