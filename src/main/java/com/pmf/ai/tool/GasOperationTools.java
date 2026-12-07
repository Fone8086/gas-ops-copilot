package com.pmf.ai.tool;

import com.pmf.ai.client.RevenueClient;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 燃气营收核心业务工具集（Function Calling）。
 *
 * <p>通过 {@link RevenueClient} 网关解耦底层数据源，将客户账户与气费账单实时查询能力
 * 注册为结构化 AI Tool，确保动态运营数据严格来自权威业务系统。</p>
 */
@Slf4j
@Component
public class GasOperationTools {

    private final RevenueClient revenueClient;

    public GasOperationTools(RevenueClient revenueClient) {
        this.revenueClient = revenueClient;
    }

    @Tool("查询客户燃气账户实时信息，返回户号、用气地址、账户状态、欠费与余额、年累计用气档位及表具状态。适用于查询客户资料、欠费余额、表具关阀或停气原因。")
    public String queryCustomerAccount(@P("客户ID或户号（例如 1001 或 HZ20250001）。若对话中未提供，须先向用户追问，禁止猜测。") String customerId) {
        log.info("[Tool] queryCustomerAccount invoked: customerId={}", customerId);
        return revenueClient.findCustomerAccount(customerId)
                .orElseGet(() -> String.format("未查询到客户[%s]的燃气账户记录，请核对客户ID或户号是否正确。", customerId));
    }

    @Tool("根据账单编号、户号或客户ID查询气费账单明细与缴费状态（状态枚举：0-未发布，1-已发布待缴费，3-已销账）。适用于核对账单金额、用气量、阶梯单价、抄表读数及缴费截止日期。")
    public String queryGasBill(@P("账单编号、户号或客户ID（例如 BILL202501002、HZ20250002 或 1002）。若对话中未提供，须先向用户追问。") String billIdentifier) {
        log.info("[Tool] queryGasBill invoked: billIdentifier={}", billIdentifier);
        return revenueClient.findGasBill(billIdentifier)
                .orElseGet(() -> String.format("未查询到标识为[%s]的气费账单，请核对账单编号、户号或客户ID。", billIdentifier));
    }
}
