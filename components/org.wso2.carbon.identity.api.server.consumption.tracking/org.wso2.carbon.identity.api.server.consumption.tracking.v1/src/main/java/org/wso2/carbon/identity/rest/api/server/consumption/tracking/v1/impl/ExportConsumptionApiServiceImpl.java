/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.impl;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.cxf.jaxrs.ext.MessageContext;
import org.wso2.carbon.context.PrivilegedCarbonContext;
import org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.ExportConsumptionApiService;
import org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.model.Error;
import org.wso2.carbon.usage.data.exporter.ConsumptionDataExportService;
import org.wso2.carbon.utils.multitenancy.MultitenantConstants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import javax.ws.rs.core.Response;

/**
 * Implementation of {@link ExportConsumptionApiService}.
 *
 * <h3>Behaviour</h3>
 * <ol>
 *   <li>Verifies the caller is a super-tenant administrator (403 otherwise).</li>
 *   <li>Validates {@code fromDate} and {@code toDate} as ISO-8601 (YYYY-MM-DD) dates (400 otherwise).</li>
 *   <li>Looks up the {@link ConsumptionDataExportService} OSGi service from
 *       {@link PrivilegedCarbonContext} (503 when unavailable).</li>
 *   <li>Delegates ZIP generation to the service, streams the result as
 *       {@code application/zip} with an appropriate {@code Content-Disposition} header.</li>
 * </ol>
 *
 * <h3>OSGi service discovery</h3>
 * The {@link ConsumptionDataExportService} is fetched at request time via
 * {@code PrivilegedCarbonContext.getOSGiService()} so that the API module
 * does not need its own DS component or a static service holder, keeping
 * it compatible with IS 5.11.0 – 7.2.0 without any additional wiring.
 */
public class ExportConsumptionApiServiceImpl implements ExportConsumptionApiService {

    private static final Log LOG = LogFactory.getLog(ExportConsumptionApiServiceImpl.class);

    /** Template for the outer ZIP filename returned to the browser. */
    private static final String ZIP_FILENAME_TEMPLATE = "consumption-report-%s-to-%s.zip";

    /** Template for the JSON entry name inside the ZIP. */
    private static final String JSON_ENTRY_FILENAME_TEMPLATE = "consumption-report-%s-to-%s.json";

    /** Standard error code prefix for the Usage-Tracking API. */
    private static final String ERROR_CODE_PREFIX = "UTK-";

    // -------------------------------------------------------------------------
    // Error codes
    // -------------------------------------------------------------------------
    private static final String ERR_CODE_FORBIDDEN        = ERROR_CODE_PREFIX + "60001";
    private static final String ERR_CODE_BAD_DATE         = ERROR_CODE_PREFIX + "60002";
    private static final String ERR_CODE_SERVICE_MISSING  = ERROR_CODE_PREFIX + "60003";
    private static final String ERR_CODE_IO               = ERROR_CODE_PREFIX + "65001";
    private static final String ERR_CODE_INTERNAL         = ERROR_CODE_PREFIX + "65002";

    @Override
    public Response exportConsumption(String fromDate, String toDate, MessageContext messageContext) {

        // ── 1. Super-tenant check ──────────────────────────────────────────
        String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
        if (!MultitenantConstants.SUPER_TENANT_DOMAIN_NAME.equals(tenantDomain)) {
            String description = "Tenant '" + tenantDomain + "' is not allowed to access " +
                    "consumption export. Only the super-tenant is permitted.";
            if (LOG.isDebugEnabled()) {
                LOG.debug(description);
            }
            return buildErrorResponse(Response.Status.FORBIDDEN, ERR_CODE_FORBIDDEN,
                    "Access denied.", description);
        }

        // ── 2. Date parameter validation ──────────────────────────────────
        if (fromDate == null || fromDate.trim().isEmpty()) {
            return buildErrorResponse(Response.Status.BAD_REQUEST, ERR_CODE_BAD_DATE,
                    "Missing parameter.", "Query parameter 'fromDate' is required.");
        }
        if (toDate == null || toDate.trim().isEmpty()) {
            return buildErrorResponse(Response.Status.BAD_REQUEST, ERR_CODE_BAD_DATE,
                    "Missing parameter.", "Query parameter 'toDate' is required.");
        }

        LocalDate startDate;
        LocalDate endDate;
        try {
            startDate = LocalDate.parse(fromDate.trim());
        } catch (DateTimeParseException e) {
            return buildErrorResponse(Response.Status.BAD_REQUEST, ERR_CODE_BAD_DATE,
                    "Invalid date format.",
                    "Parameter 'fromDate' must be in YYYY-MM-DD format. Received: '" + fromDate + "'.");
        }
        try {
            endDate = LocalDate.parse(toDate.trim());
        } catch (DateTimeParseException e) {
            return buildErrorResponse(Response.Status.BAD_REQUEST, ERR_CODE_BAD_DATE,
                    "Invalid date format.",
                    "Parameter 'toDate' must be in YYYY-MM-DD format. Received: '" + toDate + "'.");
        }

        if (startDate.isAfter(endDate)) {
            return buildErrorResponse(Response.Status.BAD_REQUEST, ERR_CODE_BAD_DATE,
                    "Invalid date range.",
                    "'fromDate' (" + fromDate + ") must not be after 'toDate' (" + toDate + ").");
        }

        // ── 3. OSGi service lookup ─────────────────────────────────────────
        // Fetched at request time so we never hold a stale reference and remain
        // compatible with the optional dynamic availability of the service across
        // all IS versions (5.11.0 – 7.2.0).
        ConsumptionDataExportService exportService = (ConsumptionDataExportService)
                PrivilegedCarbonContext.getThreadLocalCarbonContext()
                        .getOSGiService(ConsumptionDataExportService.class, null);

        if (exportService == null) {
            String description = "ConsumptionDataExportService is currently unavailable. " +
                    "Ensure the usage-data-exporter bundle is active.";
            LOG.warn(description);
            return buildErrorResponse(Response.Status.SERVICE_UNAVAILABLE, ERR_CODE_SERVICE_MISSING,
                    "Service unavailable.", description);
        }

        // ── 4. Delegate to the export service and stream the ZIP ──────────
        String normalizedFrom = fromDate.trim();
        String normalizedTo   = toDate.trim();
        String zipFilename    = String.format(ZIP_FILENAME_TEMPLATE, normalizedFrom, normalizedTo);
        String jsonEntryName  = String.format(JSON_ENTRY_FILENAME_TEMPLATE, normalizedFrom, normalizedTo);

        try {
            byte[] zipBytes = exportService.exportConsumptionDataAsZip(startDate, endDate, jsonEntryName);

            // Write to a temp file so CXF/JAX-RS can stream it without keeping
            // the entire payload in memory for large exports.
            File tempFile = File.createTempFile("is-consumption-export-", ".zip");
            tempFile.deleteOnExit();
            try (FileOutputStream fos = new FileOutputStream(tempFile)) {
                fos.write(zipBytes);
            }

            if (LOG.isDebugEnabled()) {
                LOG.debug("Consumption export successful for range " + normalizedFrom + " to " + normalizedTo
                        + " (" + zipBytes.length + " bytes).");
            }

            return Response.ok(tempFile)
                    .type("application/zip")
                    .header("Content-Disposition", "attachment; filename=\"" + zipFilename + "\"")
                    .build();

        } catch (IOException e) {
            String msg = "I/O error writing consumption ZIP for range " + normalizedFrom + " to " + normalizedTo;
            LOG.error(msg, e);
            return buildErrorResponse(Response.Status.INTERNAL_SERVER_ERROR, ERR_CODE_IO,
                    "Export failed.", msg);
        } catch (Exception e) {
            String msg = "Unexpected error exporting consumption data for range "
                    + normalizedFrom + " to " + normalizedTo;
            LOG.error(msg, e);
            return buildErrorResponse(Response.Status.INTERNAL_SERVER_ERROR, ERR_CODE_INTERNAL,
                    "Export failed.", msg);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /**
     * Build a JSON error response using the {@link Error} model.
     *
     * @param status      HTTP status to set on the response
     * @param code        API-level error code (e.g. "UTK-60001")
     * @param message     short human-readable message
     * @param description longer description of the problem
     * @return the completed JAX-RS {@link Response}
     */
    private Response buildErrorResponse(Response.Status status, String code,
                                        String message, String description) {
        Error error = new Error()
                .code(code)
                .message(message)
                .description(description);
        return Response.status(status).entity(error).build();
    }
}
