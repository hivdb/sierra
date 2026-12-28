/*

    Copyright (C) 2026 Stanford HIVDB team

    Sierra is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    Sierra is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package edu.stanford.hivdb.web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

import com.google.gson.JsonParseException;

import edu.stanford.hivdb.utilities.Json;

/**
 * Handles exceptions not caught by the services. Without this mapper
 * the servlet container returns an error page with the full stack trace.
 */
@Provider
public class UncaughtExceptionMapper implements ExceptionMapper<Throwable> {

	private static final Logger LOGGER = Logger.getLogger(UncaughtExceptionMapper.class.getName());

	@Override
	public Response toResponse(Throwable exc) {
		if (exc instanceof WebApplicationException) {
			return ((WebApplicationException) exc).getResponse();
		}
		if (exc instanceof JsonParseException) {
			return makeResponse(Status.BAD_REQUEST, "InvalidRequest", "Request body is not a valid JSON request");
		}
		LOGGER.log(Level.SEVERE, "Uncaught exception", exc);
		return makeResponse(
			Status.INTERNAL_SERVER_ERROR, "InternalServerError", GraphQLErrorFormatter.GENERIC_MESSAGE);
	}

	private static Response makeResponse(Status status, String type, String message) {
		Map<String, Object> error = new LinkedHashMap<>();
		error.put("type", type);
		error.put("message", message);
		error.put("locations", null);
		Map<String, Object> output = new LinkedHashMap<>();
		output.put("errors", Collections.singletonList(error));
		output.put("data", null);
		return Response
			.status(status)
			.type(MediaType.APPLICATION_JSON)
			.entity(Json.dumps(output))
			.build();
	}

}
