package com.nailshop.service;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PaymentAllocation {

    private PaymentAllocation() {}

    // 곱셈 오버플로 없이 원 단위 절사 후 가장 큰 나머지부터 1원씩 배분
    public static List<Long> allocate(List<Long> weights, long amount) {
        BigInteger total = weights.stream().map(BigInteger::valueOf)
                .reduce(BigInteger.ZERO, BigInteger::add);

        if (amount < 0 || BigInteger.valueOf(amount).compareTo(total) > 0
                || weights.stream().anyMatch(value -> value < 0)) {
            throw new IllegalArgumentException("배분 금액 범위 오류");
        }

        List<Long> result = new ArrayList<>();
        if (total.signum() == 0) {
            for (int i = 0; i < weights.size(); i++) result.add(0L);
            return result;
        }

        List<BigInteger> remainders = new ArrayList<>();
        List<Integer> order = new ArrayList<>();
        long allocated = 0;

        for (int i = 0; i < weights.size(); i++) {
            var division = BigInteger.valueOf(weights.get(i))
                    .multiply(BigInteger.valueOf(amount)).divideAndRemainder(total);
            long share = division[0].longValueExact();
            result.add(share);
            remainders.add(division[1]);
            order.add(i);
            allocated += share;
        }

        // 동일 나머지는 기존 시술 행 순서 우선
        order.sort(Comparator.comparing(
                (Integer i) -> remainders.get(i)).reversed()
                .thenComparingInt(Integer::intValue));

        for (int i = 0; i < amount - allocated; i++) {
            int index = order.get(i);
            result.set(index, result.get(index) + 1);
        }

        return result;
    }
}