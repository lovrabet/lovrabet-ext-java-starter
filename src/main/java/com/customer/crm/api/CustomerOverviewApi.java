package com.customer.crm.api;

import com.customer.crm.CrmDatasets;
import com.lovrabet.ext.sdk.Api;
import com.lovrabet.ext.sdk.ApiException;
import com.lovrabet.ext.sdk.ApiHandler;
import com.lovrabet.ext.sdk.ApiParam;
import com.lovrabet.ext.sdk.ApiRequest;
import com.lovrabet.ext.sdk.ApiResponse;
import com.lovrabet.ext.sdk.Context;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Aggregates a customer's profile, contacts, opportunities, and visit records across dbId=10048 tables.
 */
@Api(
        path = "/crm/customers/{customerId}/overview",
        method = "GET",
        summary = "查询客户全景详情",
        description = "聚合客户基本信息、联系人列表、商机列表和拜访记录",
        tags = {"crm", "customer"},
        params = {
                @ApiParam(name = "customerId", in = ApiParam.In.PATH, type = "string",
                        required = true, description = "客户ID", example = "29")
        }
)
public class CustomerOverviewApi implements ApiHandler {

    @Override
    public ApiResponse handle(ApiRequest req) {
        String customerId = req.path("customerId");
        if (customerId == null || customerId.isBlank()) {
            throw new ApiException(400, "INVALID_CUSTOMER_ID", "customerId is required");
        }

        Context.log().info("Fetching CRM customer overview: customerId={}", customerId);

        Map<String, Object> customer = Context.dataset(CrmDatasets.CUSTOMER).findOne(customerId);
        if (customer == null || customer.isEmpty()) {
            Context.log().warn("CRM customer not found: customerId={}", customerId);
            throw new ApiException(404, "CUSTOMER_NOT_FOUND", "Customer not found: " + customerId);
        }

        Map<String, Object> relationFilter = new LinkedHashMap<>();
        relationFilter.put("customer_id", customerId);
        relationFilter.put("currentPage", 1);
        relationFilter.put("pageSize", 20);

        Map<String, Object> contacts = Context.dataset(CrmDatasets.CUSTOMER_CONTACT).list(relationFilter);
        Map<String, Object> opportunities = Context.dataset(CrmDatasets.BIZ_OPPORTUNITY).list(relationFilter);
        Map<String, Object> visits = Context.dataset(CrmDatasets.VISIT_RECORD).list(relationFilter);

        Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("customer", customer);
        overview.put("contacts", contacts);
        overview.put("opportunities", opportunities);
        overview.put("visits", visits);
        return ApiResponse.ok(overview);
    }
}
