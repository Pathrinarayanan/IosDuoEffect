package com.duomotion.core.math

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

public class Quaternion {

    public var w: Float = 1f
        internal set
    public var x: Float = 0f
        internal set
    public var y: Float = 0f
        internal set
    public var z: Float = 0f
        internal set

    public fun set(w: Float, x: Float, y: Float, z: Float): Quaternion {
        this.w = w; this.x = x; this.y = y; this.z = z
        return this
    }

    public fun setFrom(other: Quaternion): Quaternion = set(other.w, other.x, other.y, other.z)

    public fun setIdentity(): Quaternion = set(1f, 0f, 0f, 0f)

    public fun setFromRotationVector(values: FloatArray, size: Int = values.size): Quaternion {
        if (size < 3) return setIdentity()
        val vx = values[0]
        val vy = values[1]
        val vz = values[2]
        val vw = if (size >= 4) {
            values[3]
        } else {
            val t = 1f - vx * vx - vy * vy - vz * vz
            if (t > 0f) sqrt(t) else 0f
        }
        return set(vw, vx, vy, vz).normalize()
    }

    public fun setFromAxisAngle(ax: Float, ay: Float, az: Float, radians: Float): Quaternion {
        val len = sqrt(ax * ax + ay * ay + az * az)
        if (len < 1e-9f) return setIdentity()
        val half = radians * 0.5f
        val s = sin(half) / len
        return set(kotlin.math.cos(half), ax * s, ay * s, az * s)
    }

    public fun normalize(): Quaternion {
        val n2 = w * w + x * x + y * y + z * z
        if (n2 < 1e-12f) return setIdentity()
        val inv = 1f / sqrt(n2)
        return set(w * inv, x * inv, y * inv, z * inv)
    }

    public fun setConjugateOf(q: Quaternion): Quaternion = set(q.w, -q.x, -q.y, -q.z)

    public fun setProduct(a: Quaternion, b: Quaternion): Quaternion {
        val rw = a.w * b.w - a.x * b.x - a.y * b.y - a.z * b.z
        val rx = a.w * b.x + a.x * b.w + a.y * b.z - a.z * b.y
        val ry = a.w * b.y - a.x * b.z + a.y * b.w + a.z * b.x
        val rz = a.w * b.z + a.x * b.y - a.y * b.x + a.z * b.w
        return set(rw, rx, ry, rz)
    }

    public fun setRelative(reference: Quaternion, current: Quaternion): Quaternion {
        val rw = reference.w
        val rx = -reference.x
        val ry = -reference.y
        val rz = -reference.z
        val cw = current.w
        val cx = current.x
        val cy = current.y
        val cz = current.z
        return set(
            rw * cw - rx * cx - ry * cy - rz * cz,
            rw * cx + rx * cw + ry * cz - rz * cy,
            rw * cy - rx * cz + ry * cw + rz * cx,
            rw * cz + rx * cy - ry * cx + rz * cw,
        )
    }

    public fun dot(other: Quaternion): Float =
        w * other.w + x * other.x + y * other.y + z * other.z

    public fun setSlerp(a: Quaternion, b: Quaternion, t: Float): Quaternion {
        var cos = a.dot(b)
        var bw = b.w; var bx = b.x; var by = b.y; var bz = b.z
        if (cos < 0f) {
            cos = -cos; bw = -bw; bx = -bx; by = -by; bz = -bz
        }
        if (cos > 0.9995f) {
            return set(
                a.w + (bw - a.w) * t,
                a.x + (bx - a.x) * t,
                a.y + (by - a.y) * t,
                a.z + (bz - a.z) * t,
            ).normalize()
        }
        val theta = kotlin.math.acos(DuoMath.clamp(cos, -1f, 1f))
        val sinTheta = sin(theta)
        val wa = sin((1f - t) * theta) / sinTheta
        val wb = sin(t * theta) / sinTheta
        return set(
            a.w * wa + bw * wb,
            a.x * wa + bx * wb,
            a.y * wa + by * wb,
            a.z * wa + bz * wb,
        ).normalize()
    }

    public fun angleTo(other: Quaternion): Float {
        val d = DuoMath.clamp(abs(dot(other)), -1f, 1f)
        return 2f * kotlin.math.acos(d)
    }

    public fun screenNormalX(): Float = 2f * (x * z + w * y)

    public fun screenNormalY(): Float = 2f * (y * z - w * x)

    public fun screenNormalZ(): Float = 1f - 2f * (x * x + y * y)

    override fun toString(): String = "Quaternion(w=$w, x=$x, y=$y, z=$z)"
}
