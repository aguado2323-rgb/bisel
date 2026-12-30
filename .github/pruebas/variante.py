"""Deja el código como en la variante pedida. Solo para el diagnóstico de Play Protect."""
import re, sys
partes = sys.argv[1].split("+")
M = "app/src/main/AndroidManifest.xml"; A = "app/src/main/kotlin/com/bisel/launcher/Actualizador.kt"; G = "app/build.gradle.kts"
m = open(M).read(); a = open(A).read(); g = open(G).read()
def permiso(*ps):
    global m
    for p in ps:
        n = re.sub(r'\n    <uses-permission android:name="android\.permission\.%s"[^>]*/>' % p, "", m); assert n != m, p; m = n
if "sinpermiso" in partes: permiso("REQUEST_INSTALL_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION", "REQUEST_DELETE_PACKAGES")
if "sincodigo" in partes:
    i = a.index("    private fun entregar("); f = a.index("    private companion object", i)
    a = a[:i] + '    private fun entregar(f: File, paquete: String) { throw java.io.IOException("Se instala desde el navegador: ${f.name} $paquete") }\n\n' + a[f:]
    i = a.index("    override fun onReceive("); f = a.index("    companion object {", i)
    a = a[:i] + "    override fun onReceive(contexto: Context, intent: Intent) {}\n\n" + a[f:]
    a = a.replace("contexto.packageManager.canRequestPackageInstalls()", "false").replace("Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES", "Settings.ACTION_APPLICATION_DETAILS_SETTINGS")
    s = "app/src/main/kotlin/com/bisel/launcher/Sistema.kt"; t = open(s).read()
    t = t.replace('Consola.permitir(contexto.packageName, "REQUEST_INSTALL_PACKAGES") && pm.canRequestPackageInstalls()', "false"); open(s, "w").write(t)
if "minimo" in partes: permiso("MANAGE_EXTERNAL_STORAGE", "QUERY_ALL_PACKAGES", "SYSTEM_ALERT_WINDOW", "KILL_BACKGROUND_PROCESSES", "WRITE_SETTINGS")
if "otronombre" in partes: g = g.replace('applicationId = "com.bisel.launcher"', 'applicationId = "com.bisel.launcher.diagnostico"')
open(M, "w").write(m); open(A, "w").write(a); open(G, "w").write(g)
