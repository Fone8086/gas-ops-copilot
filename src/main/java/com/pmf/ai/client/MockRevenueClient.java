package com.pmf.ai.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * 核心营收系统脱敏仿真客户端。
 *
 * <p><strong>数据脱敏声明：</strong>为保护原企业商业机密与燃气用户个人隐私，本公开仓库默认通过
 * {@code ai.revenue.mode=mock} 装配该脱敏仿真实现，提供 3 组典型营业厅业务样本以支持独立运行与测试。</p>
 */
@Component
@ConditionalOnProperty(name = "ai.revenue.mode", havingValue = "mock", matchIfMissing = true)
public class MockRevenueClient implements RevenueClient {

    private static final String ACCOUNT_1001 =
            "客户ID=1001，户号=HZ20250001，姓名=张*明，用气类型=居民生活用气，用气地址=杭州市西湖区文三路100号3幢2单元501室，"
                    + "账户状态=正常，当前欠费=0.00元，账户余额=128.50元，年累计用气量=215.4m³（第一档），表具状态=物联网表（在线正常）";

    private static final String ACCOUNT_1002 =
            "客户ID=1002，户号=HZ20250002，姓名=李*华，用气类型=居民生活用气，用气地址=杭州市拱墅区湖墅南路218号1幢1单元302室，"
                    + "账户状态=欠费停气，当前欠费=247.38元，账户余额=0.00元，年累计用气量=412.0m³（第二档），表具状态=物联网表（欠费自动关阀）";

    private static final String ACCOUNT_1003 =
            "客户ID=1003，户号=HZ20250003，姓名=王*芳，用气类型=居民生活用气，用气地址=杭州市滨江区江南大道68号5幢1单元1204室，"
                    + "账户状态=正常，当前欠费=381.30元，账户余额=0.00元，年累计用气量=620.0m³（已进入第三档阶梯气价），表具状态=普表（最近一次抄表读数偏高，建议核查）";

    private static final String BILL_1001 =
            "账单编号=BILL202501001，关联户号=HZ20250001（客户ID=1001），账期=2025-01，状态=3-已销账（已缴费），"
                    + "用气量=38.2m³，执行单价=3.10元/m³（第一档），账单金额=118.42元，抄表读数=1241.9 → 1280.1，缴费时间=2025-01-18 14:22";

    private static final String BILL_1002 =
            "账单编号=BILL202501002，关联户号=HZ20250002（客户ID=1002），账期=2025-01，状态=1-已发布（待缴费，已逾期），"
                    + "用气量=66.5m³，执行单价=3.72元/m³（第二档），账单金额=247.38元，抄表读数=2018.2 → 2084.7，缴费截止日=2025-02-10";

    private static final String BILL_1003 =
            "账单编号=BILL202501003，关联户号=HZ20250003（客户ID=1003），账期=2025-01，状态=1-已发布（待缴费），"
                    + "用气量=82.0m³，执行单价=4.65元/m³（第三档），账单金额=381.30元，抄表读数=3510.0 → 3592.0，缴费截止日=2025-02-25";

    private static final Map<String, String> ACCOUNTS = Map.of(
            "1001", ACCOUNT_1001,
            "HZ20250001", ACCOUNT_1001,
            "1002", ACCOUNT_1002,
            "HZ20250002", ACCOUNT_1002,
            "1003", ACCOUNT_1003,
            "HZ20250003", ACCOUNT_1003
    );

    private static final Map<String, String> BILLS = Map.of(
            "BILL202501001", BILL_1001,
            "1001", BILL_1001,
            "HZ20250001", BILL_1001,
            "BILL202501002", BILL_1002,
            "1002", BILL_1002,
            "HZ20250002", BILL_1002,
            "BILL202501003", BILL_1003,
            "1003", BILL_1003,
            "HZ20250003", BILL_1003
    );

    @Override
    public Optional<String> findCustomerAccount(String customerId) {
        return Optional.ofNullable(ACCOUNTS.get(normalize(customerId)));
    }

    @Override
    public Optional<String> findGasBill(String billIdentifier) {
        return Optional.ofNullable(BILLS.get(normalize(billIdentifier)));
    }

    private String normalize(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase();
    }
}
