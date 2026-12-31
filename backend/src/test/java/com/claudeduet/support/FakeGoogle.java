package com.claudeduet.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Local stand-in for Google's sign-in, token and revoke endpoints, Gmail and Calendar. Synthetic data only. */
public final class FakeGoogle {

	public static final String GMAIL = "https://www.googleapis.com/auth/gmail.readonly";

	public static final String GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send";

	public static final String CALENDAR = "https://www.googleapis.com/auth/calendar.events.readonly";

	public static final String CALENDAR_WRITE = "https://www.googleapis.com/auth/calendar.events";

	public static final List<String> ALL_SCOPES = List.of("openid", "email", "profile", GMAIL, GMAIL_SEND, CALENDAR, CALENDAR_WRITE);

	public record Account(String subject, String email) {
	}

	public static final Account ANNA = new Account("subject-anna", "anna@example.com");

	public static final Account BEN = new Account("subject-ben", "ben@example.com");

	private record Grant(Account account, List<String> scopes, String refreshToken, String nonce) {
	}

	public enum Sending {

		WORKS,
		/** The email is sent, but the app gets no answer. */
		ANSWER_LOST,
		/** The email is not sent, and the app gets no answer. */
		REQUEST_LOST

	}

	private final JsonMapper json = new JsonMapper();

	private final HttpServer server;

	private final RSAKey key;

	private final Map<String, Grant> grantsByCode = new ConcurrentHashMap<>();

	private final Map<String, Account> accountsByAccessToken = new ConcurrentHashMap<>();

	/** Every access and ID token handed out, for leak checks. */
	public final List<String> issuedTokens = new CopyOnWriteArrayList<>();

	public final List<Map<String, String>> tokenRequests = new CopyOnWriteArrayList<>();

	public final List<String> revokedTokens = new CopyOnWriteArrayList<>();

	public volatile int revokeStatus;

	public volatile int refreshStatus;

	public volatile String refreshError;

	public volatile int accessTokenSeconds;

	/** Runs while a refresh is being answered. */
	public volatile Runnable duringRefresh;

	/** An error answer. {@code reason} is Google's own word for it, {@code retryAfter} can be null. */
	public record Failure(int status, String reason, String retryAfter) {
	}

	/** Answers for the next Gmail or Calendar requests, before anything is returned. */
	public final Queue<Failure> readFailures = new ConcurrentLinkedQueue<>();

	/** Path and query of every Gmail or Calendar request. */
	public final List<URI> reads = new CopyOnWriteArrayList<>();

	/** Gmail messages by ID, in the order of a search result. A null value is a message that is gone. */
	public final Map<String, Map<String, Object>> messages = Collections.synchronizedMap(new LinkedHashMap<>());

	/** The text of every email that was sent, by its new ID, newest last. */
	public final Map<String, String> sent = Collections.synchronizedMap(new LinkedHashMap<>());

	/** The thread that each sending named. */
	public final List<String> sentThreads = new CopyOnWriteArrayList<>();

	/** Every request to send, also one that failed. */
	public final AtomicInteger sendRequests = new AtomicInteger();

	public volatile Sending sending;

	/** Answer to the next sending, which does not happen. Null: none. */
	public volatile Failure sendFailure;

	/** Runs before an email is sent. */
	public volatile Runnable duringSend;

	/** Whether a search looks at the time and the words. Only for messages added with a time. */
	public volatile boolean searches;

	/** Time and searchable text of the messages that were added with a time. */
	private final Map<String, Map.Entry<Instant, String>> searchable = new ConcurrentHashMap<>();

	/** Changes with every reset, so that a request of an earlier test cannot use up answers of a later one. */
	private final AtomicInteger resets = new AtomicInteger();

	/** Calendar events as Google returns them, in order. */
	public final List<Map<String, Object>> events = new CopyOnWriteArrayList<>();

	/** Path and query of every request to create an event, also one that failed. */
	public final List<URI> createRequests = new CopyOnWriteArrayList<>();

	/** What the app sent for every created event. */
	public final List<JsonNode> created = new CopyOnWriteArrayList<>();

	/** Holds for moving an event too. */
	public volatile Sending creating;

	/** Path and query of every request to change an event, also one that failed. */
	public final List<URI> moveRequests = new CopyOnWriteArrayList<>();

	/** What the app sent for every changed event. */
	public final List<JsonNode> moved = new CopyOnWriteArrayList<>();

	/** Answers to the next creations, which do not happen. */
	public final Queue<Failure> createFailures = new ConcurrentLinkedQueue<>();

	/** Runs before an event is created. */
	public volatile Runnable duringCreate;

	/** Whether a list of events looks at the time. Only for events added with a time. */
	private volatile boolean eventTimes;

	/** Google may return fewer events than requested, or none, although there are more. */
	public volatile int eventPageSize;

	/** Signals that wait at the subscription. */
	public final AtomicInteger signals = new AtomicInteger();

	/** How often the app asked for signals. */
	public final AtomicInteger pulls = new AtomicInteger();

	/** The confirmed signals of each request. */
	public final List<Integer> acknowledged = new CopyOnWriteArrayList<>();

	/** What the app sent to register for signals. */
	public final List<JsonNode> registrations = new CopyOnWriteArrayList<>();

	/** 200, or the error for every request about signals and for registering. */
	public volatile int signalStatus;

	public volatile int registerStatus;

	private final Path keyFile;

	/** Runs while a Gmail or Calendar request is being answered. */
	public volatile Runnable duringRead;

	public FakeGoogle() {
		try {
			key = new RSAKeyGenerator(2048).keyID("test-key").generate();
			server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		keyFile = serviceAccount();
		reset();
		server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
		server.createContext("/certs",
				(exchange) -> reply(exchange, 200, new JWKSet(key.toPublicJWK()).toJSONObject()));
		server.createContext("/auth", this::autoApprove);
		server.createContext("/token", this::token);
		server.createContext("/revoke", this::revoke);
		server.createContext("/userinfo", this::userInfo);
		server.createContext("/gmail/v1/users/me/messages", this::gmail);
		server.createContext("/gmail/v1/users/me/watch", this::register);
		server.createContext("/v1/projects/test/subscriptions/signals", this::signals);
		server.createContext("/calendar/v3/calendars/primary/events", this::calendar);
		server.start();
	}

	public void reset() {
		resets.incrementAndGet();
		grantsByCode.clear();
		accountsByAccessToken.clear();
		issuedTokens.clear();
		tokenRequests.clear();
		revokedTokens.clear();
		revokeStatus = 200;
		refreshStatus = 200;
		refreshError = null;
		accessTokenSeconds = 3600;
		duringRefresh = () -> {
		};
		readFailures.clear();
		reads.clear();
		messages.clear();
		sent.clear();
		sentThreads.clear();
		sendRequests.set(0);
		sending = Sending.WORKS;
		sendFailure = null;
		duringSend = () -> {
		};
		searchable.clear();
		searches = false;
		events.clear();
		createRequests.clear();
		created.clear();
		moveRequests.clear();
		moved.clear();
		creating = Sending.WORKS;
		createFailures.clear();
		duringCreate = () -> {
		};
		eventTimes = false;
		eventPageSize = Integer.MAX_VALUE;
		signals.set(0);
		pulls.set(0);
		acknowledged.clear();
		registrations.clear();
		signalStatus = 200;
		registerStatus = 200;
		duringRead = () -> {
		};
	}

	public String url(String path) {
		return "http://127.0.0.1:" + server.getAddress().getPort() + path;
	}

	/** Google-related settings that point the application at this server. */
	public Map<String, String> properties() {
		Map<String, String> properties = new LinkedHashMap<>();
		String provider = "spring.security.oauth2.client.provider.google.";
		properties.put(provider + "authorization-uri", url("/auth"));
		properties.put(provider + "token-uri", url("/token"));
		properties.put(provider + "jwk-set-uri", url("/certs"));
		properties.put(provider + "user-info-uri", url("/userinfo"));
		properties.put("app.google.revoke-uri", url("/revoke"));
		properties.put("app.google.gmail-url", url("/"));
		properties.put("app.google.calendar-url", url("/"));
		properties.put("app.google.retry-delay", "1ms");
		properties.put("app.google.pubsub-url", url("/"));
		properties.put("app.watch.topic", "projects/test/topics/signals");
		properties.put("app.watch.subscription", "projects/test/subscriptions/signals");
		properties.put("app.watch.key-file", keyFile.toString());
		return properties;
	}

	/** The person approves the consent page; returns the one-time code. */
	public String approve(URI authorizationRequest, Account account, List<String> scopes, String refreshToken) {
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(authorizationRequest)
			.build()
			.getQueryParams();
		String code = "code-" + UUID.randomUUID();
		grantsByCode.put(code, new Grant(account, scopes, refreshToken, query.getFirst("nonce")));
		return code;
	}

	/** Consent page for {@code TestBackendApplication}: Anna approves everything at once. */
	private void autoApprove(HttpExchange exchange) throws IOException {
		URI request = exchange.getRequestURI();
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(request).build().getQueryParams();
		String code = approve(request, ANNA, ALL_SCOPES, "refresh-" + UUID.randomUUID());
		exchange.getResponseHeaders()
			.add("Location", decode(query.getFirst("redirect_uri")) + "?code=" + code + "&state="
					+ query.getFirst("state"));
		exchange.sendResponseHeaders(302, -1);
		exchange.close();
	}

	public long refreshCount() {
		return tokenRequests.stream().filter((form) -> "refresh_token".equals(form.get("grant_type"))).count();
	}

	private void token(HttpExchange exchange) throws IOException {
		Map<String, String> form = form(exchange);
		tokenRequests.add(form);
		if ("refresh_token".equals(form.get("grant_type"))) {
			duringRefresh.run();
			if (refreshStatus != 200) {
				reply(exchange, refreshStatus, Map.of("error", String.valueOf(refreshError)));
				return;
			}
			reply(exchange, 200, Map.of("access_token", newToken("access-"), "token_type", "Bearer", "expires_in",
					accessTokenSeconds));
			return;
		}
		if (String.valueOf(form.get("grant_type")).endsWith("jwt-bearer")) {
			reply(exchange, 200, Map.of("access_token", newToken("service-"), "token_type", "Bearer", "expires_in", 3600));
			return;
		}
		Grant grant = grantsByCode.remove(form.getOrDefault("code", ""));
		if (grant == null) {
			reply(exchange, 400, Map.of("error", "invalid_grant"));
			return;
		}
		String accessToken = newToken("access-");
		accountsByAccessToken.put(accessToken, grant.account());
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("access_token", accessToken);
		body.put("id_token", idToken(grant));
		body.put("token_type", "Bearer");
		body.put("expires_in", accessTokenSeconds);
		body.put("scope", String.join(" ", grant.scopes()));
		if (grant.refreshToken() != null) {
			body.put("refresh_token", grant.refreshToken());
		}
		reply(exchange, 200, body);
	}

	private void revoke(HttpExchange exchange) throws IOException {
		revokedTokens.add(form(exchange).get("token"));
		reply(exchange, revokeStatus, Map.of());
	}

	private void userInfo(HttpExchange exchange) throws IOException {
		String header = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization"));
		Account account = accountsByAccessToken.get(header.replace("Bearer ", ""));
		if (account == null) {
			reply(exchange, 401, Map.of());
			return;
		}
		reply(exchange, 200, Map.of("sub", account.subject(), "email", account.email()));
	}

	/** Adds a message as Gmail returns it. {@code body} is the payload without the headers. */
	public void addMessage(String id, String from, String subject, List<String> labels, Map<String, Object> body) {
		Map<String, Object> payload = new LinkedHashMap<>(body);
		payload.put("headers", List.of(Map.of("name", "From", "value", from), Map.of("name", "Subject", "value", subject)));
		messages.put(id, Map.of("id", id, "threadId", "thread-" + id, "labelIds", labels, "internalDate", "1798000200000", "snippet",
				"Preview of " + id, "payload", payload));
	}

	/** A received plain text message. Switches to searches that look at time and words. */
	public void addMessage(String id, String from, String subject, Instant received, String text) {
		addMessage(id, from, subject, List.of("INBOX"), part("text/plain", text));
		Map<String, Object> message = new LinkedHashMap<>(messages.get(id));
		message.put("internalDate", String.valueOf(received.toEpochMilli()));
		messages.put(id, message);
		searchable.put(id, Map.entry(received, (from + " " + subject + " " + text).toLowerCase(Locale.ROOT)));
		searches = true;
	}

	/** An event, added in the order of time. Switches to lists that look at the time. */
	public void addEvent(String id, String title, OffsetDateTime start, OffsetDateTime end, Map<String, Object> more) {
		Map<String, Object> event = new LinkedHashMap<>(Map.of("id", id, "etag", "\"v1\"", "status", "confirmed", "summary", title,
				"creator", Map.of("self", true), "start", Map.of("dateTime", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(start)), "end",
				Map.of("dateTime", DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(end))));
		event.putAll(more);
		events.add(event);
		eventTimes = true;
	}

	/** Google gives every event that is partly in the range. */
	private List<Map<String, Object>> between(Instant from, Instant to) {
		return events.stream().filter(event -> !eventTimes || (time(event, "start").isBefore(to) && time(event, "end").isAfter(from))).toList();
	}

	private static Instant time(Map<String, Object> event, String name) {
		return OffsetDateTime.parse(((Map<?, ?>) event.get(name)).get("dateTime").toString()).toInstant();
	}

	/** Newest first, as Gmail does. */
	private List<String> matching(String query) {
		if (!searches) {
			return List.copyOf(messages.keySet());
		}
		List<String> words = Pattern.compile("(?<!from:)\"([^\"]+)\"").matcher(query).results()
			.map(word -> word.group(1).toLowerCase(Locale.ROOT))
			.toList();
		long after = seconds(query, "after:", 0);
		long before = seconds(query, "before:", Long.MAX_VALUE);
		return searchable.entrySet()
			.stream()
			.filter(entry -> entry.getValue().getKey().getEpochSecond() >= after && entry.getValue().getKey().getEpochSecond() < before)
			.filter(entry -> words.stream().allMatch(entry.getValue().getValue()::contains))
			.sorted(Comparator.comparing(entry -> entry.getValue().getKey(), Comparator.reverseOrder()))
			.map(Map.Entry::getKey)
			.toList();
	}

	private static long seconds(String query, String name, long missing) {
		return Arrays.stream(query.split(" "))
			.filter(part -> part.startsWith(name))
			.map(part -> Long.parseLong(part.substring(name.length())))
			.findFirst()
			.orElse(missing);
	}

	public static Map<String, Object> part(String type, String text) {
		return Map.of("mimeType", type, "filename", "", "body",
				Map.of("data", Base64.getUrlEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8))));
	}

	/** Records a read. Returns false when it was already answered with an error. */
	private boolean accepted(HttpExchange exchange) throws IOException {
		int started = resets.get();
		reads.add(exchange.getRequestURI());
		duringRead.run();
		if (resets.get() != started) {
			exchange.close();
			return false;
		}
		String header = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization"));
		if (!exchange.getRequestMethod().equals("GET") || !issuedTokens.contains(header.replace("Bearer ", ""))) {
			reply(exchange, 401, Map.of());
			return false;
		}
		Failure failure = readFailures.poll();
		if (failure != null) {
			if (failure.retryAfter() != null) {
				exchange.getResponseHeaders().add("Retry-After", failure.retryAfter());
			}
			reply(exchange, failure.status(), Map.of("error", Map.of("code", failure.status(), "message", "secret detail",
					"errors", List.of(Map.of("reason", failure.reason())))));
			return false;
		}
		return true;
	}

	/**
	 * Unless {@link #searches} is set it returns every message, also from Spam and Trash, up to the requested number. It
	 * always knows is:unread.
	 */
	private void gmail(HttpExchange exchange) throws IOException {
		if (exchange.getRequestURI().getPath().endsWith("/messages/send")) {
			send(exchange);
			return;
		}
		if (!accepted(exchange)) {
			return;
		}
		URI uri = exchange.getRequestURI();
		String id = uri.getPath().replaceFirst(".*/messages/?", "");
		if (!id.isEmpty()) {
			Map<String, Object> message = sent.containsKey(id) ? sentMessage(id) : messages.get(id);
			reply(exchange, (message != null) ? 200 : 404, (message != null) ? message : Map.of());
			return;
		}
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
		int most = Integer.parseInt(query.getFirst("maxResults"));
		if (decode(query.getFirst("q")).matches("in:sent after:\\d+")) {
			reply(exchange, 200, Map.of("messages",
					List.copyOf(sent.keySet()).reversed().stream().limit(most).map(found -> Map.of("id", found)).toList()));
			return;
		}
		boolean unreadOnly = decode(query.getFirst("q")).contains("is:unread");
		List<String> ids = matching(decode(query.getFirst("q")))
			.stream()
			.filter(found -> !unreadOnly || String.valueOf(messages.get(found)).contains("UNREAD"))
			.toList();
		Map<String, Object> body = new LinkedHashMap<>();
		if (!ids.isEmpty()) {
			body.put("messages", ids.stream().limit(most).map(found -> Map.of("id", found)).toList());
		}
		if (ids.size() > most) {
			body.put("nextPageToken", "next");
		}
		if (body.isEmpty()) {
			// The app asks for these two fields only, so without a match nothing is left to send
			exchange.sendResponseHeaders(204, -1);
			exchange.close();
			return;
		}
		reply(exchange, 200, body);
	}

	/** The key of a made-up service account that gets its tokens here. */
	private Path serviceAccount() {
		try {
			String pem = "-----BEGIN PRIVATE KEY-----\n" + Base64.getMimeEncoder().encodeToString(key.toRSAPrivateKey().getEncoded())
					+ "\n-----END PRIVATE KEY-----\n";
			Path file = Files.createTempFile("fake-service-account", ".json");
			file.toFile().deleteOnExit();
			json.writeValue(file.toFile(), Map.of("type", "service_account", "project_id", "test", "private_key_id", "1", "private_key",
					pem, "client_email", "watch@example.com", "client_id", "1", "token_uri", url("/token")));
			return file;
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private void register(HttpExchange exchange) throws IOException {
		registrations.add(json.readTree(new GZIPInputStream(exchange.getRequestBody()).readAllBytes()));
		if (registerStatus == 200) {
			signals.incrementAndGet();
		}
		reply(exchange, registerStatus, (registerStatus == 200) ? Map.of("historyId", "1", "expiration", "1") : Map.of());
	}

	private void signals(HttpExchange exchange) throws IOException {
		JsonNode body = json.readTree(exchange.getRequestBody().readAllBytes());
		String token = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")).replace("Bearer ", "");
		// The app keeps this token for an hour, so it can be from an earlier test
		if (signalStatus != 200 || !token.startsWith("service-")) {
			reply(exchange, (signalStatus != 200) ? signalStatus : 401, Map.of());
			return;
		}
		if (exchange.getRequestURI().getPath().endsWith(":acknowledge")) {
			acknowledged.add(body.path("ackIds").size());
			reply(exchange, 200, Map.of());
			return;
		}
		pulls.incrementAndGet();
		int waiting = signals.getAndSet(0);
		// Not what Gmail sends, because the app must not look at it
		reply(exchange, 200, (waiting == 0) ? Map.of() : Map.of("receivedMessages", Stream.iterate(1, i -> i + 1)
			.limit(waiting)
			.map(i -> Map.of("ackId", "ack" + i, "message", Map.of("data", "secretsignal", "messageId", "" + i)))
			.toList()));
	}

	private void send(HttpExchange exchange) throws IOException {
		JsonNode body = json.readTree(new GZIPInputStream(exchange.getRequestBody()).readAllBytes());
		sendRequests.incrementAndGet();
		duringSend.run();
		String token = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")).replace("Bearer ", "");
		if (!exchange.getRequestMethod().equals("POST") || !issuedTokens.contains(token)) {
			reply(exchange, 401, Map.of());
			return;
		}
		if (sendFailure != null) {
			reply(exchange, sendFailure.status(), Map.of("error", Map.of("code", sendFailure.status())));
			return;
		}
		String id = "sent" + sendRequests.get();
		if (sending != Sending.REQUEST_LOST) {
			sent.put(id, new String(Base64.getUrlDecoder().decode(body.path("raw").asString()), StandardCharsets.US_ASCII));
			sentThreads.add(body.path("threadId").asString(""));
		}
		if (sending != Sending.WORKS) {
			exchange.close();
			return;
		}
		reply(exchange, 200, Map.of("id", id));
	}

	/** With the headers that the app wrote. */
	private Map<String, Object> sentMessage(String id) {
		String head = sent.get(id).split("\r\n\r\n", 2)[0].replace("\r\n ", " ");
		List<Map<String, String>> headers = head.lines()
			.map(line -> line.split(": ", 2))
			.map(header -> Map.of("name", header[0], "value", header[1]))
			.toList();
		return Map.of("id", id, "threadId", "t", "labelIds", List.of("SENT"), "payload", Map.of("headers", headers));
	}

	/** Does not filter by date or state: it returns the events in pages. */
	private void calendar(HttpExchange exchange) throws IOException {
		String id = exchange.getRequestURI().getPath().replaceFirst(".*/events/?", "");
		if (exchange.getRequestMethod().equals("POST")) {
			// Java cannot send PATCH, so Google's library names it in a header
			if ("PATCH".equals(exchange.getRequestHeaders().getFirst("X-HTTP-Method-Override"))) {
				move(exchange, id);
			}
			else {
				create(exchange);
			}
			return;
		}
		if (!accepted(exchange)) {
			return;
		}
		if (!id.isEmpty()) {
			Map<String, Object> event = events.stream().filter(one -> id.equals(one.get("id"))).findFirst().orElse(null);
			reply(exchange, (event != null) ? 200 : 404, (event != null) ? event : Map.of());
			return;
		}
		MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(exchange.getRequestURI())
			.build()
			.getQueryParams();
		int from = Integer.parseInt(query.getOrDefault("pageToken", List.of("0")).getFirst());
		int most = Math.min(eventPageSize, Integer.parseInt(query.getFirst("maxResults")));
		String word = (query.getFirst("q") != null) ? decode(query.getFirst("q")).toLowerCase(Locale.ROOT) : "";
		List<Map<String, Object>> found = between(Instant.parse(query.getFirst("timeMin")), Instant.parse(query.getFirst("timeMax")))
			.stream()
			.filter(event -> String.valueOf(event.get("summary")).toLowerCase(Locale.ROOT).contains(word))
			.toList();
		int to = Math.min(found.size(), from + most);
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("timeZone", "Asia/Ho_Chi_Minh");
		body.put("items", found.subList(from, to));
		if (to < found.size()) {
			body.put("nextPageToken", String.valueOf(to));
		}
		reply(exchange, 200, body);
	}

	/** Changes the event only while it has the version that the request names. */
	private void move(HttpExchange exchange, String id) throws IOException {
		JsonNode body = json.readTree(new GZIPInputStream(exchange.getRequestBody()).readAllBytes());
		moveRequests.add(exchange.getRequestURI());
		duringCreate.run();
		Failure failure = createFailures.poll();
		Map<String, Object> event = events.stream().filter(one -> id.equals(one.get("id"))).findFirst().orElse(null);
		int status = (failure != null) ? failure.status() : (event == null) ? 404
				: Objects.equals(event.get("etag"), exchange.getRequestHeaders().getFirst("If-Match")) ? 200 : 412;
		if (status != 200) {
			reply(exchange, status, Map.of("error", Map.of("code", status)));
			return;
		}
		if (creating != Sending.REQUEST_LOST) {
			moved.add(body);
			Map<String, Object> changed = new LinkedHashMap<>(event);
			body.propertyStream().forEach(value -> changed.put(value.getKey(), json.convertValue(value.getValue(), Map.class)));
			changed.put("etag", event.get("etag") + "-moved");
			events.set(events.indexOf(event), changed);
		}
		if (creating != Sending.WORKS) {
			exchange.close();
			return;
		}
		reply(exchange, 200, Map.of("id", id));
	}

	private void create(HttpExchange exchange) throws IOException {
		JsonNode body = json.readTree(new GZIPInputStream(exchange.getRequestBody()).readAllBytes());
		createRequests.add(exchange.getRequestURI());
		duringCreate.run();
		String token = String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")).replace("Bearer ", "");
		if (!issuedTokens.contains(token)) {
			reply(exchange, 401, Map.of());
			return;
		}
		Failure failure = createFailures.poll();
		if (failure != null) {
			reply(exchange, failure.status(), Map.of("error", Map.of("code", failure.status())));
			return;
		}
		String id = body.path("id").asString();
		if (events.stream().anyMatch(event -> id.equals(event.get("id")))) {
			reply(exchange, 409, Map.of("error", Map.of("code", 409)));
			return;
		}
		if (creating != Sending.REQUEST_LOST) {
			created.add(body);
			boolean times = eventTimes || events.isEmpty();
			addEvent(id, body.path("summary").asString(), OffsetDateTime.parse(body.path("start").path("dateTime").asString()),
					OffsetDateTime.parse(body.path("end").path("dateTime").asString()), Map.of());
			eventTimes = times;
		}
		if (creating != Sending.WORKS) {
			exchange.close();
			return;
		}
		reply(exchange, 200, Map.of("id", id));
	}

	private String idToken(Grant grant) {
		Instant now = Instant.now();
		JWTClaimsSet claims = new JWTClaimsSet.Builder().issuer("https://accounts.google.com")
			.subject(grant.account().subject())
			.audience("test-client")
			.claim("email", grant.account().email())
			.claim("nonce", grant.nonce())
			.issueTime(Date.from(now))
			.expirationTime(Date.from(now.plusSeconds(3600)))
			.build();
		SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(),
				claims);
		try {
			jwt.sign(new RSASSASigner(key));
		}
		catch (JOSEException ex) {
			throw new IllegalStateException(ex);
		}
		String value = jwt.serialize();
		issuedTokens.add(value);
		return value;
	}

	private String newToken(String prefix) {
		String token = prefix + UUID.randomUUID();
		issuedTokens.add(token);
		return token;
	}

	private static Map<String, String> form(HttpExchange exchange) throws IOException {
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		Map<String, String> form = new LinkedHashMap<>();
		for (String pair : body.split("&")) {
			String[] parts = pair.split("=", 2);
			form.put(decode(parts[0]), (parts.length > 1) ? decode(parts[1]) : "");
		}
		return form;
	}

	private static String decode(String value) {
		return URLDecoder.decode(value, StandardCharsets.UTF_8);
	}

	private void reply(HttpExchange exchange, int status, Object body) throws IOException {
		byte[] bytes = json.writeValueAsBytes(body);
		exchange.getResponseHeaders().add("Content-Type", "application/json");
		exchange.sendResponseHeaders(status, bytes.length);
		exchange.getResponseBody().write(bytes);
		exchange.close();
	}

}
