package com.cafeboober.naver.feature.navigation

import com.cafeboober.naver.core.routing.Maneuver
import com.cafeboober.naver.core.routing.ManeuverType
import com.cafeboober.naver.core.routing.ManeuverType.*

/** Textos de maniobra en español de México (cortos: se leen de reojo en moto). */
object Instructions {

    fun action(m: Maneuver): String = when (m.type) {
        STRAIGHT -> "sigue derecho"
        LEFT -> "gira a la izquierda"
        SLIGHT_LEFT -> "toma ligeramente a la izquierda"
        SHARP_LEFT -> "gira cerrado a la izquierda"
        RIGHT -> "gira a la derecha"
        SLIGHT_RIGHT -> "toma ligeramente a la derecha"
        SHARP_RIGHT -> "gira cerrado a la derecha"
        KEEP_LEFT -> "mantente a la izquierda"
        KEEP_RIGHT -> "mantente a la derecha"
        UTURN -> "da vuelta en U"
        ROUNDABOUT -> if (m.roundaboutExit > 0) "en la glorieta toma la ${ordinal(m.roundaboutExit)} salida" else "entra a la glorieta"
        EXIT_LEFT -> "toma la salida a la izquierda"
        EXIT_RIGHT -> "toma la salida a la derecha"
        ARRIVE -> "llegarás a tu destino"
    }

    /** Título corto para el panel (≥ 24 sp). */
    fun title(m: Maneuver): String = when (m.type) {
        STRAIGHT -> "Derecho"
        LEFT, SHARP_LEFT -> "Izquierda"
        SLIGHT_LEFT -> "Leve izq."
        RIGHT, SHARP_RIGHT -> "Derecha"
        SLIGHT_RIGHT -> "Leve der."
        KEEP_LEFT -> "Carril izq."
        KEEP_RIGHT -> "Carril der."
        UTURN -> "Vuelta en U"
        ROUNDABOUT -> if (m.roundaboutExit > 0) "Glorieta · salida ${m.roundaboutExit}" else "Glorieta"
        EXIT_LEFT -> "Salida izq."
        EXIT_RIGHT -> "Salida der."
        ARRIVE -> "Destino"
    }

    /** Ángulo del ícono de flecha (0 = arriba, + = derecha). */
    fun arrowAngle(t: ManeuverType): Float = when (t) {
        STRAIGHT, ARRIVE, ROUNDABOUT -> 0f
        SLIGHT_LEFT, KEEP_LEFT, EXIT_LEFT -> -40f
        LEFT -> -90f
        SHARP_LEFT -> -135f
        SLIGHT_RIGHT, KEEP_RIGHT, EXIT_RIGHT -> 40f
        RIGHT -> 90f
        SHARP_RIGHT -> 135f
        UTURN -> 180f
    }

    private fun ordinal(n: Int) = listOf("primera", "segunda", "tercera", "cuarta", "quinta", "sexta").getOrElse(n - 1) { "$n.ª" }
}
