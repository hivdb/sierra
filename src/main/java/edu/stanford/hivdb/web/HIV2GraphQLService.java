/*

    Copyright (C) 2022 Stanford HIVDB team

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
import java.util.List;
import java.util.Map;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

import edu.stanford.hivdb.graphql.SierraSchema;
import edu.stanford.hivdb.hivfacts.hiv2.HIV2;
import edu.stanford.hivdb.utilities.Json;
import graphql.ExecutionInput;
import graphql.ExecutionResult;
import graphql.GraphQL;
import graphql.schema.GraphQLSchema;

@Path("/hiv2/graphql")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class HIV2GraphQLService {

	private final GraphQL graphql;

	public HIV2GraphQLService() {
		GraphQLSchema schema = SierraSchema.makeSchema(HIV2.getInstance());
		graphql = GraphQL.newGraphQL(schema).build();
	}

	private static class GraphQLRequest {
		public String query;
		public Map<String, Object> variables;
	}

	@POST
	public Response execute(String x) {
		GraphQLRequest request = Json.loads(x, GraphQLRequest.class);
		String query = request.query;
		Object context = null;
		Map<String, Object> variables = request.variables;
		if (query == null) { query = ""; }
		if (variables == null) {variables = Collections.emptyMap(); }
		ExecutionInput input = (
			ExecutionInput
			.newExecutionInput()
			.query(query).context(context).variables(variables)
			.build()
		);
		ExecutionResult result = graphql.execute(input);
		List<Map<String, Object>> errors = GraphQLErrorFormatter.format(result.getErrors());
		Map<String, Object> output = new LinkedHashMap<>();
		Status status = Status.OK;
		if (!errors.isEmpty()) {
			// react-relay rejected when
			// key "errors" presented even it's empty
			output.put("errors", errors);
			status = Status.BAD_REQUEST;
		}
		output.put("data", result.getData());
		return Response
			.status(status)
			.type(MediaType.APPLICATION_JSON)
			.entity(Json.dumps(output))
			.build();
	}
}
