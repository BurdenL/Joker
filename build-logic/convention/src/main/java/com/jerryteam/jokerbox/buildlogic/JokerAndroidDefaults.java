package com.jerryteam.jokerbox.buildlogic;

import org.gradle.api.JavaVersion;
import org.gradle.api.Project;
import org.gradle.api.artifacts.VersionCatalog;
import org.gradle.api.artifacts.VersionCatalogsExtension;
import org.gradle.api.artifacts.dsl.DependencyHandler;

final class JokerAndroidDefaults {

    static final int COMPILE_SDK = 37;
    static final int TARGET_SDK = 36;
    static final int MIN_SDK = 24;
    static final JavaVersion JAVA_VERSION = JavaVersion.VERSION_11;

    private JokerAndroidDefaults() {
    }

    static void addComposeCoreDependencies(Project project) {
        VersionCatalog libs = project.getExtensions()
            .getByType(VersionCatalogsExtension.class)
            .named("libs");
        DependencyHandler deps = project.getDependencies();

        deps.add("implementation", deps.platform(libs.findLibrary("androidx-compose-bom").orElseThrow()));
        deps.add("implementation", libs.findLibrary("androidx-compose-material3").orElseThrow());
        deps.add("implementation", libs.findLibrary("androidx-compose-ui").orElseThrow());
        deps.add("implementation", libs.findLibrary("androidx-compose-ui-graphics").orElseThrow());
        deps.add("implementation", libs.findLibrary("androidx-core-ktx").orElseThrow());
        if (!":core".equals(project.getPath())) {
            deps.add("implementation", project.project(":core"));
        }
        deps.add("testImplementation", libs.findLibrary("junit").orElseThrow());
    }
}
