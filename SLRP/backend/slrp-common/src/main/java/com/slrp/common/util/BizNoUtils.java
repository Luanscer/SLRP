package com.slrp.common.util;

import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * 业务编号生成工具。
 */
public final class BizNoUtils {

    private BizNoUtils() {
    }

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");

    /** 手机号校验 */
    public static boolean isPhone(String phone) {
        return phone != null && PHONE.matcher(phone).matches();
    }

    /** 手机号脱敏：138****8000 */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 生成订单号：yyyyMMddHHmmss + 6 位随机数。
     * <p>19 位纯数字，便于展示与人工核对；唯一性由 t_order.uk_order_no 兜底。</p>
     */
    public static String orderNo() {
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int rand = ThreadLocalRandom.current().nextInt(100000, 1000000);
        return ts + rand;
    }

    /**
     * 生成 8 位数字核销码。
     * <p>空间 10^8，对毕设级订单量足够；唯一性由 t_order.uk_verify_code 兜底。
     * 注意首位不为 0，避免前端当数字处理时丢位。</p>
     */
    public static String verifyCode() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        StringBuilder sb = new StringBuilder(8);
        sb.append(r.nextInt(1, 10));
        for (int i = 1; i < 8; i++) {
            sb.append(r.nextInt(0, 10));
        }
        return sb.toString();
    }

    /** 退款单号：RF + 时间戳 + 4 位随机 */
    public static String refundNo() {
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "RF" + ts + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    /** 支付流水号：PAY + 时间戳 + 4 位随机 */
    public static String paymentNo() {
        String ts = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return "PAY" + ts + ThreadLocalRandom.current().nextInt(1000, 10000);
    }
}
