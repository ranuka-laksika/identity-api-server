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

package org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import io.swagger.annotations.ApiResponse;
import io.swagger.annotations.ApiResponses;
import io.swagger.annotations.Authorization;
import org.apache.cxf.jaxrs.ext.MessageContext;
import org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.impl.ExportConsumptionApiServiceImpl;
import org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.model.Error;

import java.io.File;
import javax.validation.constraints.*;
import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.Context;
import javax.ws.rs.core.Response;

/**
 * JAX-RS resource class for the /export-consumption endpoint.
 *
 * <p>This class is a thin delegation layer generated from the OpenAPI spec.
 * All business logic lives in {@link ExportConsumptionApiServiceImpl}.
 *
 * <p>The endpoint is mounted under the base path configured in beans.xml /
 * web.xml:
 * <pre>
 *   GET /t/{tenant-domain}/api/server/v1/usage-tracking/export-consumption
 * </pre>
 */
@Path("/export-consumption")
@Api(description = "the export-consumption API")
@Consumes({"application/json"})
@Produces({"application/json"})
public class ExportConsumptionApi {

    @Context
    MessageContext messageContext;

    /*
     * The service implementation is instantiated once per web-app by Spring
     * (see usage-tracking-v1-cxf.xml).  To keep generated code clean the
     * delegate is wired via the @Autowired-equivalent Spring setter, but a
     * direct instantiation also works because the impl has no constructor
     * dependencies – it fetches the OSGi service via PrivilegedCarbonContext.
     */
    private final ExportConsumptionApiService delegate = new ExportConsumptionApiServiceImpl();

    // -------------------------------------------------------------------------
    // GET /export-consumption
    // -------------------------------------------------------------------------

    @GET
    @Produces({"application/zip"})
    @ApiOperation(
            value = "Export API Consumption Data",
            notes = "Export API consumption/usage data for a given date range as a ZIP file. " +
                    "The ZIP archive contains a JSON report with per-API, per-application " +
                    "request counts and last-accessed timestamps. " +
                    "Only super-tenant administrators may call this endpoint.",
            response = File.class,
            authorizations = {
                    @Authorization(value = "BasicAuth"),
                    @Authorization(value = "OAuth2")
            },
            tags = {"Consumption Export"}
    )
    @ApiResponses(value = {
            @ApiResponse(code = 200, message = "OK. Usage data exported successfully.", response = File.class),
            @ApiResponse(code = 400, message = "Bad Request. Missing or invalid fromDate/toDate parameters.",
                    response = Error.class),
            @ApiResponse(code = 401, message = "Unauthorized. The user is not authenticated.",
                    response = Error.class),
            @ApiResponse(code = 403, message = "Forbidden. Only super-tenant admins can export consumption data.",
                    response = Error.class),
            @ApiResponse(code = 503, message = "Service Unavailable. ConsumptionDataExportService not available.",
                    response = Error.class),
            @ApiResponse(code = 500, message = "Internal Server Error. Error occurred while exporting usage data.",
                    response = Error.class)
    })
    public Response exportConsumptionGet(
            @NotNull
            @ApiParam(value = "Start date of the export range (inclusive). Format: YYYY-MM-DD.",
                    required = true, example = "2026-01-01")
            @QueryParam("fromDate") String fromDate,

            @NotNull
            @ApiParam(value = "End date of the export range (inclusive). Format: YYYY-MM-DD.",
                    required = true, example = "2026-03-31")
            @QueryParam("toDate") String toDate) {

        return delegate.exportConsumption(fromDate, toDate, messageContext);
    }
}
