package com.pmf.ai.tool;

import com.pmf.ai.client.MockRevenueClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GasOperationToolsTest {

    private final GasOperationTools tools = new GasOperationTools(new MockRevenueClient());

    @Test
    void queryCustomerAccount_shouldNormalizeIdentifierAndReturnAccount() {
        String result = tools.queryCustomerAccount("  hz20250002 ");

        assertThat(result)
                .contains("客户ID=1002")
                .contains("账户状态=欠费停气")
                .contains("247.38元")
                .contains("欠费自动关阀");
    }

    @Test
    void queryCustomerAccount_shouldReturnGroundedFallbackWhenNotFound() {
        String result = tools.queryCustomerAccount("9999");

        assertThat(result)
                .contains("未查询到客户[9999]")
                .doesNotContain("欠费=");
    }

    @Test
    void queryGasBill_shouldResolveByBillNoOrCustomerId() {
        String byBillNo = tools.queryGasBill("bill202501003");
        String byCustomerId = tools.queryGasBill("1003");

        assertThat(byBillNo)
                .isEqualTo(byCustomerId)
                .contains("82.0m³")
                .contains("4.65元/m³")
                .contains("381.30元");
    }

    @Test
    void queryGasBill_shouldReturnGroundedFallbackWhenNotFound() {
        String result = tools.queryGasBill("BILL999999");

        assertThat(result).contains("未查询到标识为[BILL999999]的气费账单");
    }
}
