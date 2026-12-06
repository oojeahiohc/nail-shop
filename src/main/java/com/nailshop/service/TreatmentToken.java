package com.nailshop.service;

import com.nailshop.domain.ReservationItem;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

// 실제 시술 및 최신 결제 정보의 SHA-256 확인 토큰
public final class TreatmentToken {

    private TreatmentToken() {}

    // 시술 항목 ID 순으로 정렬하고 동일한 필드 순서로 바이트 변환
    public static String create(Long reservationId, List<ReservationItem> items,
            Long latestPaymentId, String latestPaymentStatus, long retainedAmount) {
        try {
            var buffer = new ByteArrayOutputStream();

            try (var out = new DataOutputStream(buffer)) {
                out.writeLong(reservationId);
                out.writeInt(items.size());

                for (var item : items.stream()
                        .sorted(Comparator.comparing(ReservationItem::id)).toList()) {
                    out.writeLong(item.id());
                    out.writeLong(item.serviceId());
                    out.writeUTF(item.itemType());
                    out.writeUTF(item.serviceName());
                    out.writeLong(item.price());
                    out.writeInt(item.durationMinutes());
                }

                out.writeBoolean(latestPaymentId != null);
                if (latestPaymentId != null) {
                    out.writeLong(latestPaymentId);
                    out.writeUTF(latestPaymentStatus);
                }
                out.writeLong(retainedAmount);
            }

            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(buffer.toByteArray());

            return HexFormat.of().formatHex(hash);
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("시술 확인 토큰을 생성할 수 없습니다.", e);
        }
    }
}