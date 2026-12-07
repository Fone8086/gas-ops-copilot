package com.pmf.ai.client;

import java.util.Optional;

/**
 * 燃气核心营收系统远程查询网关抽象。
 *
 * <p>生产环境中由 OpenFeign 客户端实现该接口，对接核心营收微服务（客户档案服务与计费账单服务）；
 * 开源脱敏演示与本地开发环境下通过 {@code ai.revenue.mode=mock} 切换至 {@link MockRevenueClient}，
 * 保证上层 Function Calling 工具与 Prompt 编排零耦合。</p>
 */
public interface RevenueClient {

    /**
     * 按客户 ID 或户号查询客户燃气账户实时状态。
     */
    Optional<String> findCustomerAccount(String customerId);

    /**
     * 按账单编号、户号或客户 ID 查询气费账单明细与缴费状态。
     */
    Optional<String> findGasBill(String billIdentifier);
}
