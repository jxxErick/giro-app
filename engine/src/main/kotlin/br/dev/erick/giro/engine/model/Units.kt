package br.dev.erick.giro.engine.model

/** Standard gravity, used to express accelerations in G. */
const val STANDARD_GRAVITY = 9.80665

fun Double.kmhToMps(): Double = this / 3.6

fun Double.mpsToKmh(): Double = this * 3.6
