package com.customer.crm.api;

import com.customer.crm.CrmDatasets;
import com.lovrabet.ext.sdk.Api;
import com.lovrabet.ext.sdk.ApiHandler;
import com.lovrabet.ext.sdk.ApiParam;
import com.lovrabet.ext.sdk.ApiRequest;
import com.lovrabet.ext.sdk.ApiResponse;
import com.lovrabet.ext.sdk.Context;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Queries CRM customers (dbId=10048) with pagination and echoes current operator principal.
 */
@Api(
        path = "/crm/customers",
        method = "GET",
        summary = "分页查询客户列表",
        description = "按页码、页大小和客户名称分页查询 CRM 客户列表，并返回当前操作人信息",
        tags = {"crm", "customer"},
        params = {
                @ApiParam(name = "currentPage", in = ApiParam.In.QUERY, type = "integer",
                        defaultValue = "1", description = "当前页码，从 1 开始", example = "1"),
                @ApiParam(name = "pageSize", in = ApiParam.In.QUERY, type = "integer",
                        defaultValue = "10", description = "每页条数", example = "10"),
                @ApiParam(name = "customerName", in = ApiParam.In.QUERY, type = "string",
                        description = "按客户名称模糊筛选", example = "云兔")
        }
)
public class CustomerListApi implements ApiHandler {

    @Override
    public ApiResponse handle(ApiRequest req) {
        int currentPage = parseInt(req.query("currentPage", "1"), 1);
        int pageSize = parseInt(req.query("pageSize", "10"), 10);

        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("currentPage", currentPage);
        filter.put("pageSize", pageSize);

        String customerName = req.query("customerName");
        if (customerName != null && !customerName.isBlank()) {
            filter.put("customer_name", customerName);
        }

        Context.log().info("Querying CRM customers: page={}, pageSize={}, customerName={}, operator={}",
                currentPage, pageSize, customerName, Context.principal().userId());

        Map<String, Object> customers = Context.dataset(CrmDatasets.CUSTOMER).list(filter);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("operator", Context.principal());
        result.put("customers", customers);
        return ApiResponse.ok(result);
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (Exception e) {
            return fallback;
        }
    }
}
