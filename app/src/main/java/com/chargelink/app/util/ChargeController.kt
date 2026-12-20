package com.chargelink.app.util

/**
 * Corta la carga de la batería a nivel de sistema cuando hay acceso root.
 *
 * Android no expone ninguna API pública para "cortar corriente"; la única
 * forma fiable de pausar la carga es escribir en los nodos del kernel (sysfs)
 * a través de `su`. Cada fabricante usa rutas distintas, por eso se prueban
 * varias candidatas.
 *
 * Además de usar root, la app puede avisar al usuario para que desconecte el
 * cargador y enviar un mensaje a la PC (para un futuro corte de corriente
 * externo). Ver [stopCharging] y [resumeCharging].
 */
object ChargeController {

    /** Nodo de sysfs y valores para detener/reanudar la carga. */
    data class Node(val path: String, val stopValue: String, val resumeValue: String)

    sealed interface CutResult {
        /** Se consiguió cortar la carga vía root. */
        data object Cut : CutResult

        /** No hay `su`/root disponible. */
        data object NoRoot : CutResult

        /** Hay root pero no se encontró ningún nodo de sysfs compatible. */
        data object Unsupported : CutResult
    }

    private val candidates = listOf(
        Node("/sys/class/power_supply/battery/input_suspend", "1", "0"),
        Node("/sys/class/power_supply/main/input_suspend", "1", "0"),
        Node("/sys/class/qcom-battery/input_suspend", "1", "0"),
        Node("/sys/class/power_supply/battery/charging_enabled", "0", "1"),
        Node("/sys/class/power_supply/main/charging_enabled", "0", "1"),
        Node("/sys/class/power_supply/battery/battery_charging_enabled", "0", "1")
    )

    @Volatile
    private var activeNode: Node? = null

    /** Intenta cortar la carga. Solo la primera vez por proceso; al reanudar se borra. */
    fun stopCharging(): CutResult {
        activeNode?.let { return CutResult.Cut }

        if (!isRootAvailable()) {
            ChargeLog.i("ChargeController: root no disponible")
            return CutResult.NoRoot
        }

        for (node in candidates) {
            if (!su("test -e ${node.path}")) continue
            if (su("echo ${node.stopValue} > ${node.path}")) {
                ChargeLog.i("ChargeController: carga pausada via ${node.path}=${node.stopValue}")
                activeNode = node
                return CutResult.Cut
            }
        }

        ChargeLog.w("ChargeController: ningun nodo sysfs compatible")
        return CutResult.Unsupported
    }

    /** Restaura el valor original para que la carga vuelva a funcionar. */
    fun resumeCharging() {
        val node = activeNode ?: return
        su("echo ${node.resumeValue} > ${node.path}")
        ChargeLog.i("ChargeController: carga reanudada via ${node.path}=${node.resumeValue}")
        activeNode = null
    }

    fun isCutActive(): Boolean = activeNode != null

    fun isRootAvailable(): Boolean {
        val result = suOut("id -u")
        return result.exitCode == 0 && result.output.trim() == "0"
    }

    private fun su(command: String): Boolean = suOut(command).exitCode == 0

    private fun suOut(command: String): SuOutput {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().readText().trim()
            val exit = process.waitFor()
            SuOutput(exit, output)
        } catch (t: Throwable) {
            ChargeLog.w("ChargeController: ${t.message}")
            SuOutput(-1, "")
        }
    }

    private data class SuOutput(val exitCode: Int, val output: String)
}