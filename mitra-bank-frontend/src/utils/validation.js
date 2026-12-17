import Decimal from 'decimal.js';

export const isValidAmount = amount => {

    try {

        const value = String(amount);

        if (!/^\d+(\.\d{1,2})?$/.test(value)) {
            return false;
        }

        const decimal = new Decimal(value);

        return decimal.isFinite() &&

            decimal.greaterThan(0) &&

            decimal.lessThanOrEqualTo(
                '99999999999999999.99'
            );

    } catch {

        return false;

    }

};