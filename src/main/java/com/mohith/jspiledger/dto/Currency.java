package com.mohith.jspiledger.dto;

// conversions from google
public enum Currency {
    BASE(1.0f),
    USD(1.0f),
    EUR(1.09f),
    GBP(1.27f),
    CHF(1.13f),
    INR(0.012f),
    JPY(0.0067f),
    AUD(0.66f),
    CAD(0.74f),
    CNY(0.14f),
    SGD(0.74f),
    AED(0.27f);

    private final float factor;

    Currency(float factor) {
        assert factor > 0;
        this.factor = factor;
    }

    public double convertToBase(double value) {
        return value * factor;
    }

    public double convertFromBase(double value) {
        return value / factor;
    }
}
