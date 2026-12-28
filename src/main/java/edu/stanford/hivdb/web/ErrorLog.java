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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import edu.stanford.hivdb.utilities.Json;

/**
 * Writes the exceptions of one request to the server log, under one error ID.
 * The ID is returned to the client, so the log can be found from a response.
 *
 * Each exception is one line of JSON: CloudWatch stores every line as a
 * separate event, which would leave the ID apart from the stack trace.
 */
final class ErrorLog {

	private static final Logger LOGGER = Logger.getLogger(ErrorLog.class.getName());

	// These limits keep one request from flooding the log
	private static final int MAX_EXCEPTIONS = 10;
	private static final int MAX_CAUSES = 5;
	private static final int MAX_FRAMES = 20;
	private static final int MAX_MESSAGE_LENGTH = 500;

	private final String errorId = UUID.randomUUID().toString();
	private int numExceptions = 0;

	String getErrorId() {
		return errorId;
	}

	void write(Throwable exc) {
		if (++numExceptions <= MAX_EXCEPTIONS) {
			LOGGER.warning(toJson(exc));
		}
	}

	String toJson(Throwable exc) {
		List<Map<String, Object>> exceptions = new ArrayList<>();
		for (Throwable cur = exc; cur != null && exceptions.size() < MAX_CAUSES; cur = cur.getCause()) {
			List<String> frames = new ArrayList<>();
			StackTraceElement[] stackTrace = cur.getStackTrace();
			for (int i = 0; i < Math.min(stackTrace.length, MAX_FRAMES); i ++) {
				frames.add(stackTrace[i].toString());
			}
			String message = cur.getMessage();
			if (message != null && message.length() > MAX_MESSAGE_LENGTH) {
				message = message.substring(0, MAX_MESSAGE_LENGTH) + "...";
			}
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("exception", cur.getClass().getName());
			item.put("message", message);
			item.put("stackTrace", frames);
			exceptions.add(item);
		}
		Map<String, Object> output = new LinkedHashMap<>();
		output.put("errorId", errorId);
		output.put("exceptions", exceptions);
		return Json.dumpsUgly(output);
	}

}
