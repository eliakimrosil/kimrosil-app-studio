package com.kimrosil.beltdeflect;

public final class AcousticFftProcessor {

    /**
     * In-place Cooley-Tukey Radix-2 Decimation-in-Time Fast Fourier Transform.
     */
    public static void fft(double[] real, double[] imag) {
        int n = real.length;
        if (n <= 1) return;

        // Bit reversal permutation
        int j = 0;
        for (int i = 0; i < n - 1; i++) {
            if (i < j) {
                double tempR = real[i];
                real[i] = real[j];
                real[j] = tempR;

                double tempI = imag[i];
                imag[i] = imag[j];
                imag[j] = tempI;
            }
            int k = n / 2;
            while (k <= j) {
                j -= k;
                k /= 2;
            }
            j += k;
        }

        // Danielson-Lanczos section
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2.0 * Math.PI / len;
            double wlenR = Math.cos(angle);
            double wlenI = Math.sin(angle);
            for (int i = 0; i < n; i += len) {
                double wR = 1.0;
                double wI = 0.0;
                for (int m = 0; m < len / 2; m++) {
                    double uR = real[i + m];
                    double uI = imag[i + m];
                    double vR = real[i + m + len / 2] * wR - imag[i + m + len / 2] * wI;
                    double vI = real[i + m + len / 2] * wI + imag[i + m + len / 2] * wR;

                    real[i + m] = uR + vR;
                    imag[i + m] = uI + vI;
                    real[i + m + len / 2] = uR - vR;
                    imag[i + m + len / 2] = uI - vI;

                    double nextWR = wR * wlenR - wI * wlenI;
                    double nextWI = wR * wlenI + wI * wlenR;
                    wR = nextWR;
                    wI = nextWI;
                }
            }
        }
    }

    /**
     * Isolates dominant peak fundamental frequency between minHz and maxHz with parabolic interpolation.
     */
    public static float findDominantFrequency(double[] real, double[] imag, int sampleRate, float minHz, float maxHz) {
        int n = real.length;
        int half = n / 2;
        double binResolution = (double) sampleRate / n;

        int minBin = (int) Math.max(1, Math.floor(minHz / binResolution));
        int maxBin = (int) Math.min(half - 2, Math.ceil(maxHz / binResolution));

        double maxMag = 0.0;
        int peakBin = -1;

        double[] magnitudes = new double[half];
        for (int i = minBin; i <= maxBin; i++) {
            magnitudes[i] = Math.sqrt(real[i] * real[i] + imag[i] * imag[i]);
            if (magnitudes[i] > maxMag) {
                maxMag = magnitudes[i];
                peakBin = i;
            }
        }

        // Noise gate threshold check
        if (peakBin <= 1 || maxMag < 0.005) {
            return 0.0f;
        }

        // Parabolic Interpolation around peak bin for sub-bin frequency accuracy
        double alpha = magnitudes[peakBin - 1];
        double beta = magnitudes[peakBin];
        double gamma = magnitudes[peakBin + 1];
        double delta = 0.0;
        double denom = (alpha - 2.0 * beta + gamma);
        if (Math.abs(denom) > 1e-6) {
            delta = 0.5 * (alpha - gamma) / denom;
        }

        float refinedHz = (float) ((peakBin + delta) * binResolution);
        if (refinedHz < minHz) refinedHz = minHz;
        if (refinedHz > maxHz) refinedHz = maxHz;
        return refinedHz;
    }

    public static float[] calculateSpectrumMagnitudes(double[] real, double[] imag, int numBars) {
        float[] bars = new float[numBars];
        int n = real.length;
        int half = n / 2;
        int step = half / numBars;
        if (step < 1) step = 1;

        for (int b = 0; b < numBars; b++) {
            double sum = 0.0;
            int start = b * step;
            int end = Math.min(half, start + step);
            for (int i = start; i < end; i++) {
                sum += Math.sqrt(real[i] * real[i] + imag[i] * imag[i]);
            }
            double avg = sum / (end - start + 1);
            bars[b] = (float) Math.min(1.0, avg * 5.0);
        }
        return bars;
    }
}