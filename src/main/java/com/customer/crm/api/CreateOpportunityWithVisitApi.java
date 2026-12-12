package com.customer.crm.api;

import com.customer.crm.CrmDatasets;
import com.lovrabet.ext.sdk.Api;
import com.lovrabet.ext.sdk.ApiException;
import com.lovrabet.ext.sdk.ApiHandler;
import com.lovrabet.ext.sdk.ApiRequest;
import com.lovrabet.ext.sdk.ApiResponse;
import com.lovrabet.ext.sdk.Context;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Creates a business opportunity and its initial visit record atomically within an explicit transaction.
 */
@Api(path = "/crm/opportunities/create-with-visit", method = "POST")
public class CreateOpportunityWithVisitApi implements ApiHandler {

    @Override
    @SuppressWarnings("unchecked")
    public ApiResponse handle(ApiRequest req) throws Exception {
        Map<String, Object> body = req.body(Map.class);
        if (body == null || body.get("customerId") == null) {
            throw new ApiException(400, "INVALID_PARAM", "customerId is required");
        }

        Object customerId = body.get("customerId");
        Object employeeId = body.getOrDefault("employeeId", 28);
        String oppName = stringOrDefault(body.get("opportunityName"), "新商机");
        Object amount = body.getOrDefault("amount", 10000);
        String visitNote = stringOrDefault(body.get("visitNote"), "首次商机跟进拜访");
        String visitResult = stringOrDefault(body.get("visitResult"), "跟进中");
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String visitTime = stringOrDefault(body.get("visitTime"), now);
        boolean simulateError = Boolean.TRUE.equals(body.get("simulateError"));

        Context.log().info("Creating opportunity with visit: customerId={}, employeeId={}, opportunityName={}, simulateError={}",
                customerId, employeeId, oppName, simulateError);

        Map<String, Object> result = Context.db().transaction(tx -> {
            Map<String, Object> oppPayload = new LinkedHashMap<>();
            oppPayload.put("customer_id", customerId);
            oppPayload.put("employee_id", employeeId);
            oppPayload.put("opportunity_name", oppName);
            oppPayload.put("amount", amount);
            oppPayload.put("status", body.getOrDefault("status", 1));
            oppPayload.put("gmt_create", now);
            oppPayload.put("gmt_modified", now);
            Map<String, Object> createdOpp = tx.dataset(CrmDatasets.BIZ_OPPORTUNITY).create(oppPayload);

            Map<String, Object> visitPayload = new LinkedHashMap<>();
            visitPayload.put("customer_id", customerId);
            visitPayload.put("employee_id", employeeId);
            visitPayload.put("visit_time", visitTime);
            visitPayload.put("visit_result", visitResult);
            visitPayload.put("is_deleted", 0);
            visitPayload.put("gmt_create", now);
            visitPayload.put("gmt_modified", now);
            if (createdOpp != null && createdOpp.get("opportunity_id") != null) {
                visitPayload.put("opportunity_id", createdOpp.get("opportunity_id"));
            }
            visitPayload.put("visit_note", visitNote);
            Map<String, Object> createdVisit = tx.dataset(CrmDatasets.VISIT_RECORD).create(visitPayload);

            Context.log().info("Created opportunity and visit inside tx={}: oppId={}, visitId={}",
                    tx.txId(),
                    createdOpp != null ? createdOpp.get("opportunity_id") : null,
                    createdVisit != null ? createdVisit.get("record_id") : null);

            if (simulateError) {
                Context.log().warn("Simulating exception to trigger rollback for tx={}", tx.txId());
                throw new ApiException(400, "SIMULATED_TX_ROLLBACK", "Simulated error to verify cross-dataset rollback");
            }

            Map<String, Object> txResult = new LinkedHashMap<>();
            txResult.put("opportunity", createdOpp);
            txResult.put("visit", createdVisit);
            return txResult;
        });

        return ApiResponse.ok(result);
    }

    private static String stringOrDefault(Object val, String fallback) {
        if (val == null) {
            return fallback;
        }
        String text = String.valueOf(val);
        return text.isBlank() ? fallback : text;
    }
}
