package com.macdroid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ExprTest {
    private fun eval(s: String, deg: Boolean = false) = Expr.evaluate(s, deg)

    @Test fun arithmeticAndPrecedence() {
        assertEquals(14.0, eval("2+3*4"), 1e-9)
        assertEquals(20.0, eval("(2+3)*4"), 1e-9)
        assertEquals(-5.0, eval("-2-3"), 1e-9)
        assertEquals(2.5, eval("10/4"), 1e-9)
        assertEquals(512.0, eval("2^3^2"), 1e-9)   // right associative
        assertEquals(1.0, eval("10 % 3"), 1e-9)
    }

    @Test fun symbolsAndFunctions() {
        assertEquals(6.0, eval("2×3"), 1e-9)
        assertEquals(3.0, eval("9÷3"), 1e-9)
        assertEquals(Math.PI * 2, eval("2π"), 1e-9)
        assertEquals(120.0, eval("5!"), 1e-9)
        assertEquals(3.0, eval("sqrt(9)"), 1e-9)
        assertEquals(1.0, eval("sin(90)", deg = true), 1e-9)
        assertEquals(0.0, eval("sin(0)"), 1e-9)
    }

    @Test fun errors() {
        assertThrows(Exception::class.java) { eval("2+") }
        assertThrows(Exception::class.java) { eval("2+*3") }
        assertEquals(3.0, eval("(1+2"), 1e-9)   // a missing ")" is tolerated, like a calculator
        assertNull(Expr.tryEvaluate("hello"))
        assertNull(Expr.tryEvaluate("42"))
        assertEquals(4.0, Expr.tryEvaluate("2+2")!!, 1e-9)
    }

    @Test fun formatting() {
        assertEquals("4", Expr.format(4.0))
        assertEquals("0.5", Expr.format(0.5))
        assertEquals("Error", Expr.format(Double.NaN))
        assertEquals("0.3333333333", Expr.format(1.0 / 3))
    }
}
