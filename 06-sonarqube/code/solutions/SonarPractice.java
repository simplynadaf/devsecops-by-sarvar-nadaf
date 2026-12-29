package com.sarvarnadaf.devsecops.practice;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.net.ssl.SSLContext;

/**
 * Homework solution for part 6: the practice class with every SonarQube finding fixed.
 * Compare it with ../SonarPractice.java (the version with the planted mistakes).
 */
public class SonarPractice {

    private static final SecureRandom RANDOM = new SecureRandom();

    // Fixed vulnerability: AES in GCM mode instead of DES (done on camera)
    public byte[] encryptOld(byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        return cipher.getAlgorithm().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    // Fixed vulnerability: TLS 1.3 instead of TLS 1.0 (done on camera)
    public SSLContext oldTls() throws GeneralSecurityException {
        return SSLContext.getInstance("TLSv1.3");
    }

    // Fixed bug: cast before dividing, so the decimals are kept
    public double average(int total, int count) {
        return (double) total / count;
    }

    // Fixed duplication: one method, the copy now calls it
    public int priceWithTax(int price, int qty) {
        int total = price * qty;
        if (total > 1000) {
            total = total - 50;
        }
        if (total > 5000) {
            total = total - 200;
        }
        int tax = total * 18 / 100;
        int shipping = total > 500 ? 0 : 40;
        return (total + tax + shipping) / 10 * 10;
    }

    public int priceWithTaxAgain(int price, int qty) {
        return priceWithTax(price, qty);
    }

    // Fixed smells: no empty catch, no System.out, no unused field
    public int luckyNumber() {
        return RANDOM.nextInt(100);
    }
}
