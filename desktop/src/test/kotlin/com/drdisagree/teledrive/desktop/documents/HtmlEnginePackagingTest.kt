package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The 2.1.0 field-test failure (problem 2): the packaged app's HTML
 * engine died with NoClassDefFoundError javafx/scene/control/Control
 * because javafx-controls (and javafx-media) were never declared with
 * the OS classifier — OpenJFX's transitive jars are empty stubs.
 * Compile stayed green (nothing references Control directly) and the
 * engine fixture skipped (toolkit would not start), so the breakage
 * only showed on his PC.
 *
 * This test loads — without initializing, so no display/toolkit is
 * needed — one key class from every module in javafx.web's graph,
 * from the same runtime classpath the installer copies into the app
 * image. On the broken configuration it fails with
 * ClassNotFoundException for javafx.scene.control.Control; the
 * verifyHtmlEnginePackaging Gradle task is the packaging-side gate.
 */
class HtmlEnginePackagingTest {

    @Test
    fun everyJavaFxModuleClassLoadsFromTheRuntimeClasspath() {
        val required = listOf(
            "javafx.beans.Observable", // javafx-base
            "javafx.scene.Scene", // javafx-graphics
            "javafx.scene.control.Control", // javafx-controls
            "javafx.scene.media.MediaPlayer", // javafx-media
            "javafx.scene.web.WebView", // javafx-web
            "javafx.embed.swing.JFXPanel" // javafx-swing
        )
        required.forEach { name ->
            val loaded = Class.forName(name, false, javaClass.classLoader)
            assertNotNull(name, loaded)
            // The class must come from a real classified jar, not an
            // empty stub: its .class resource has to be readable.
            val resource = "/" + name.replace('.', '/') + ".class"
            assertNotNull("$name resource $resource", javaClass.getResource(resource))
            val source = loaded.protectionDomain?.codeSource?.location?.path.orEmpty()
            assertTrue(
                "$name should load from a classified JavaFX jar, was: $source",
                source.contains("javafx-") && source.endsWith(".jar")
            )
        }
    }
}
