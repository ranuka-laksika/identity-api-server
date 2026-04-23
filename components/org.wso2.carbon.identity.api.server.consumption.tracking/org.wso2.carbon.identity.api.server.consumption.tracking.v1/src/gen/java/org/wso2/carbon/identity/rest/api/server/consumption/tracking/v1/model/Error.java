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

package org.wso2.carbon.identity.rest.api.server.consumption.tracking.v1.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;

import java.util.Objects;
import javax.validation.constraints.NotNull;

/**
 * Generic error response model returned when an API operation fails.
 */
@ApiModel(description = "Generic error response")
public class Error {

    @NotNull
    private String code;
    @NotNull
    private String message;
    private String description;
    private String traceId;

    @ApiModelProperty(required = true, example = "UTK-60001",
            value = "An error code returned by the server.")
    @JsonProperty("code")
    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Error code(String code) {
        this.code = code;
        return this;
    }

    @ApiModelProperty(required = true, example = "Some Error Message",
            value = "A short, human-readable summary of the error.")
    @JsonProperty("message")
    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Error message(String message) {
        this.message = message;
        return this;
    }

    @ApiModelProperty(example = "Some Error Description",
            value = "A human-readable explanation specific to this occurrence of the problem.")
    @JsonProperty("description")
    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Error description(String description) {
        this.description = description;
        return this;
    }

    @ApiModelProperty(example = "e0fbcfeb-3617-43c4-8dd0-7b7d38e13047",
            value = "A unique identifier for the particular occurrence of the problem.")
    @JsonProperty("traceId")
    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public Error traceId(String traceId) {
        this.traceId = traceId;
        return this;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Error error = (Error) o;
        return Objects.equals(code, error.code) &&
                Objects.equals(message, error.message) &&
                Objects.equals(description, error.description) &&
                Objects.equals(traceId, error.traceId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, message, description, traceId);
    }

    @Override
    public String toString() {
        return "Error{" +
                "code='" + code + '\'' +
                ", message='" + message + '\'' +
                ", description='" + description + '\'' +
                ", traceId='" + traceId + '\'' +
                '}';
    }
}
