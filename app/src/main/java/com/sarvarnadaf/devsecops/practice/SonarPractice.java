package com.sarvarnadaf.devsecops.practice;

import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.net.ssl.SSLContext;

/**
 * Practice code for the SonarQube part of the course.
 * It has classic mistakes ON PURPOSE (weak crypto, copy and paste, messy code)
 * so every SonarQube measure has something to show. Nothing in the app calls it. Fix it as homework.
 */
public class SonarPractice {

    private String unusedNote = "remove me";

    // Vulnerability: DES is a weak, broken cipher
    public byte[] encryptOld(byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        return cipher.getAlgorithm().getBytes();
    }

    // Vulnerability: an old TLS version
    public SSLContext oldTls() throws Exception {
        return SSLContext.getInstance("TLSv1.3");
    }

    // Bug: integer division, the result loses its decimals
    public double average(int total, int count) {
        double result = total / count;
        return result;
    }

    // Code smell: the same block twice (copy and paste), see priceWithTaxAgain
    public int priceWithTax(int price, int qty) {
        int total = 0;
        for (int i = 0; i < qty; i++) {
            total = total + price;
        }
        if (total > 1000) {
            total = total - 50;
        }
        if (total > 5000) {
            total = total - 200;
        }
        int tax = total * 18 / 100;
        int shipping = total > 500 ? 0 : 40;
        int rounded = (total + tax + shipping) / 10 * 10;
        System.out.println("price " + rounded);
        return rounded;
    }

    public int priceWithTaxAgain(int price, int qty) {
        int total = 0;
        for (int i = 0; i < qty; i++) {
            total = total + price;
        }
        if (total > 1000) {
            total = total - 50;
        }
        if (total > 5000) {
            total = total - 200;
        }
        int tax = total * 18 / 100;
        int shipping = total > 500 ? 0 : 40;
        int rounded = (total + tax + shipping) / 10 * 10;
        System.out.println("price " + rounded);
        return rounded;
    }

    public int luckyNumber() {
        try {
            return new SecureRandom().nextInt(100);
        } catch (Exception e) {
        }
        return 7;
    }
}
