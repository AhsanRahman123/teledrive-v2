package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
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
 *
 * The 2.1.1 round then proved the jars are only half the closure:
 * the jlink runtime image lacked the JDK modules JavaFX requires
 * (jdk.unsupported.desktop above all) and the engine died on
 * jdk/swing/interop/SwingInterOpUtils. Those classes are listed in
 * [everyJdkModuleClassInTheEngineClosureLoads] for the record, but
 * this test JVM is a full JDK where they always exist — the gates
 * that actually catch a missing JDK module are
 * verifyHtmlEnginePackaging (closure derived from the jars' module
 * descriptors vs the jlink module list) and
 * verifyHtmlEngineRuntime (the engine run from the packaged
 * runtime image in CI).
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

    @Test
    fun everyJdkModuleClassInTheEngineClosureLoads() {
        // One key class from every JDK module the JavaFX graph
        // requires. In the packaged runtime these exist only if
        // packagedJdkModules names their modules for jlink — the
        // Gradle gates verify that; here they pin the closure list.
        val required = listOf(
            "jdk.swing.interop.SwingInterOpUtils", // jdk.unsupported.desktop
            "netscape.javascript.JSObject", // jdk.jsobject
            "org.w3c.dom.html.HTMLDocument", // jdk.xml.dom
            "java.net.http.HttpClient", // java.net.http
            "java.awt.Desktop", // java.desktop
            "java.awt.datatransfer.Clipboard", // java.datatransfer
            "java.util.prefs.Preferences", // java.prefs
            "javax.xml.parsers.DocumentBuilder", // java.xml
            "java.util.logging.Logger", // java.logging
            "sun.misc.Unsafe", // jdk.unsupported
            "jdk.jfr.Event" // jdk.jfr (static in javafx.base)
        )
        required.forEach { name ->
            assertNotNull(name, Class.forName(name, false, javaClass.classLoader))
        }
    }

    @Test
    fun findScriptEscapesTheQuery() {
        assertEquals(
            "window.find('plain', false, false, true)",
            htmlFindScript("plain", backwards = false)
        )
        assertEquals(
            "window.find('it\\'s \\\\ here', false, true, true)",
            htmlFindScript("it's \\ here", backwards = true)
        )
        assertEquals(
            "window.find('a\\nb', false, false, true)",
            htmlFindScript("a\nb", backwards = false)
        )
    }
}
