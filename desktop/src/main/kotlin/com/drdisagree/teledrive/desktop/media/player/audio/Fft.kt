package com.drdisagree.teledrive.desktop.media.player.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Complex FFT for the sizes the MDX-Net pipeline needs. The published
 * model configurations use n_fft of 5120 (2^10·5), 6144 (2^11·3) and
 * 7680 (2^9·3·5) — none of them a power of two — so this is a
 * mixed-radix Cooley–Tukey transform with radix 2/3/5 stages and a
 * naive DFT fallback for any prime remainder (never hit by the model
 * sizes, kept so the transform is total). Forward is unnormalised,
 * inverse carries the 1/n scaling, matching torch.stft / torch.istft.
 */
internal object Fft {

    /** Transforms the first [n] complex samples of [re]/[im] in place. */
    fun transform(re: FloatArray, im: FloatArray, n: Int, inverse: Boolean) {
        require(n >= 1 && re.size >= n && im.size >= n)
        if (n == 1) return
        val scratchRe = FloatArray(n)
        val scratchIm = FloatArray(n)
        rec(re, im, 0, scratchRe, scratchIm, 0, n, inverse)
        if (inverse) {
            val scale = 1.0f / n
            for (i in 0 until n) {
                re[i] *= scale
                im[i] *= scale
            }
        }
    }

    private fun smallestFactor(n: Int): Int = when {
        n % 2 == 0 -> 2
        n % 3 == 0 -> 3
        n % 5 == 0 -> 5
        else -> n
    }

    /**
     * Recursive stage: transforms a[off, off+n) in place, using
     * b[boff, boff+n) as scratch. Decimation in time: the p interleaved
     * sub-sequences are gathered into scratch, transformed there (with
     * this array's matching segment as their scratch), then combined
     * back with the stage twiddles and a p-point DFT.
     */
    private fun rec(
        aRe: FloatArray, aIm: FloatArray, aOff: Int,
        bRe: FloatArray, bIm: FloatArray, bOff: Int,
        n: Int, inverse: Boolean
    ) {
        if (n == 1) return
        val p = smallestFactor(n)
        if (p == n) {
            naive(aRe, aIm, aOff, n, inverse)
            return
        }
        val m = n / p
        for (s in 0 until p) {
            for (j in 0 until m) {
                bRe[bOff + s * m + j] = aRe[aOff + j * p + s]
                bIm[bOff + s * m + j] = aIm[aOff + j * p + s]
            }
        }
        for (s in 0 until p) {
            rec(bRe, bIm, bOff + s * m, aRe, aIm, aOff + s * m, m, inverse)
        }
        val sign = if (inverse) 1.0 else -1.0
        val vRe = DoubleArray(p)
        val vIm = DoubleArray(p)
        for (b in 0 until m) {
            for (s in 0 until p) {
                val angle = sign * 2.0 * PI * s * b / n
                val c = cos(angle)
                val sn = sin(angle)
                val eRe = bRe[bOff + s * m + b].toDouble()
                val eIm = bIm[bOff + s * m + b].toDouble()
                vRe[s] = eRe * c - eIm * sn
                vIm[s] = eRe * sn + eIm * c
            }
            for (a in 0 until p) {
                var sumRe = 0.0
                var sumIm = 0.0
                for (s in 0 until p) {
                    val angle = sign * 2.0 * PI * s * a / p
                    val c = cos(angle)
                    val sn = sin(angle)
                    sumRe += vRe[s] * c - vIm[s] * sn
                    sumIm += vRe[s] * sn + vIm[s] * c
                }
                aRe[aOff + a * m + b] = sumRe.toFloat()
                aIm[aOff + a * m + b] = sumIm.toFloat()
            }
        }
    }

    /** Direct DFT — only the fallback for prime sizes. */
    private fun naive(re: FloatArray, im: FloatArray, off: Int, n: Int, inverse: Boolean) {
        val sign = if (inverse) 1.0 else -1.0
        val outRe = DoubleArray(n)
        val outIm = DoubleArray(n)
        for (k in 0 until n) {
            var sumRe = 0.0
            var sumIm = 0.0
            for (t in 0 until n) {
                val angle = sign * 2.0 * PI * t * k / n
                val c = cos(angle)
                val sn = sin(angle)
                val xRe = re[off + t].toDouble()
                val xIm = im[off + t].toDouble()
                sumRe += xRe * c - xIm * sn
                sumIm += xRe * sn + xIm * c
            }
            outRe[k] = sumRe
            outIm[k] = sumIm
        }
        for (k in 0 until n) {
            re[off + k] = outRe[k].toFloat()
            im[off + k] = outIm[k].toFloat()
        }
    }
}
