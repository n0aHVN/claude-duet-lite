package com.claudeduet.security;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.EmailWatchStateRepository;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.KeptEmailRepository;
import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.persistence.OAuthCredential.Status;
import com.claudeduet.persistence.OAuthCredentialRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.ProgressFile;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.RunStepRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Rules for the single Google connection. */
@Service
public class GoogleConnectionService {

	public static final String GMAIL_SCOPE = "https://www.googleapis.com/auth/gmail.readonly";

	public static final String GMAIL_SEND_SCOPE = "https://www.googleapis.com/auth/gmail.send";

	public static final String CALENDAR_SCOPE = "https://www.googleapis.com/auth/calendar.events.readonly";

	/** To create events. Google allows more with it, but {@code CalendarConnector} has no way to delete one. */
	public static final String CALENDAR_WRITE_SCOPE = "https://www.googleapis.com/auth/calendar.events";

	private static final Set<String> ALL_SCOPES = Set.of(GMAIL_SCOPE, GMAIL_SEND_SCOPE, CALENDAR_SCOPE, CALENDAR_WRITE_SCOPE);

	private static final Logger log = LoggerFactory.getLogger(GoogleConnectionService.class);

	private final AppUserRepository users;

	private final OAuthCredentialRepository credentials;

	private final KeptEmailRepository emails;

	private final EmailWatchStateRepository watchStates;

	private final FoundEmailRepository foundEmails;

	private final ApprovalService approvals;

	private final RunRepository runs;

	private final RunStepRepository steps;

	private final TokenCipher cipher;

	private final ProgressFile progress;

	private final GoogleTokenClient tokenClient;

	private final FindByIndexNameSessionRepository<? extends Session> sessions;

	public GoogleConnectionService(AppUserRepository users, OAuthCredentialRepository credentials,
			KeptEmailRepository emails, EmailWatchStateRepository watchStates, FoundEmailRepository foundEmails, ApprovalService approvals, RunRepository runs, RunStepRepository steps, ProgressFile progress,
			TokenCipher cipher, GoogleTokenClient tokenClient, FindByIndexNameSessionRepository<? extends Session> sessions) {
		this.users = users;
		this.credentials = credentials;
		this.emails = emails;
		this.watchStates = watchStates;
		this.foundEmails = foundEmails;
		this.approvals = approvals;
		this.runs = runs;
		this.steps = steps;
		this.progress = progress;
		this.cipher = cipher;
		this.tokenClient = tokenClient;
		this.sessions = sessions;
	}

	public Optional<OAuthCredential> find(UUID userId) {
		return credentials.findById(userId);
	}

	/** The connection, if it works and Google granted {@code scope}. */
	public Optional<OAuthCredential> findUsable(UUID userId, String scope) {
		return find(userId).filter((credential) -> credential.getStatus() == Status.ACTIVE)
			.filter((credential) -> credential.getGrantedScopes().contains(scope));
	}

	/** Google sends a refresh token only with consent, so ask for it when the stored one will not do. */
	public boolean needsConsent() {
		return current().filter((credential) -> credential.getStatus() == Status.ACTIVE)
			.filter((credential) -> credential.getGrantedScopes().containsAll(ALL_SCOPES))
			.flatMap(this::refreshToken)
			.isEmpty();
	}

	/**
	 * Saves a completed sign-in.
	 * @param refreshToken null when Google sent none; the stored one is then kept
	 */
	@Transactional
	public AppUser connect(String googleSubject, String email, String refreshToken, Set<String> grantedScopes) {
		Optional<AppUser> known = users.findByGoogleSubject(googleSubject);
		Optional<OAuthCredential> current = current();
		if (current.isPresent()
				&& known.filter((user) -> user.getId().equals(current.get().getUserId())).isEmpty()) {
			throw new AccountMismatchException();
		}
		boolean storedIsUsable = current.filter((credential) -> credential.getStatus() == Status.ACTIVE).isPresent();
		if (refreshToken == null && !storedIsUsable) {
			throw new IllegalStateException("Google sent no refresh token");
		}
		AppUser user = known.orElseGet(() -> users.save(new AppUser(googleSubject, email)));
		user.setEmail(email);
		if (current.isPresent()) {
			OAuthCredential credential = current.get();
			credential.renew((refreshToken != null) ? cipher.encrypt(refreshToken)
					: credential.getEncryptedRefreshToken(), grantedScopes);
		}
		else {
			credentials.save(new OAuthCredential(user.getId(), cipher.encrypt(refreshToken), grantedScopes));
		}
		return user;
	}

	/** Empty when the stored value cannot be decrypted, for example after the key was changed. */
	public Optional<String> refreshToken(OAuthCredential credential) {
		try {
			return Optional.of(cipher.decrypt(credential.getEncryptedRefreshToken()));
		}
		catch (RuntimeException ex) {
			log.warn("The stored Google connection cannot be decrypted; the user must connect again");
			return Optional.empty();
		}
	}

	/** Does nothing if the user has signed in again since {@code asOf}. */
	@Transactional
	public void requireReauth(UUID userId, Instant asOf) {
		credentials.findById(userId)
			.filter((credential) -> credential.getUpdatedAt().equals(asOf))
			.ifPresent(OAuthCredential::requireReauth);
	}

	/**
	 * Deletes the stored keys, all kept emails, the content of cards and the steps of interrupted runs and ends every
	 * browser session, then asks Google to cancel the access.
	 * Local deletion comes first, so it succeeds even when Google cannot be reached.
	 * @return whether Google confirmed
	 */
	public boolean disconnect(UUID userId) {
		Optional<OAuthCredential> credential = credentials.findById(userId);
		Optional<String> refreshToken = credential.flatMap(this::refreshToken);
		credential.ifPresent((stored) -> credentials.deleteById(stored.getUserId()));
		// After the keys, so that no later read can keep an email again
		emails.deleteAllOf(userId);
		// The state first: without it a running check finds and says nothing more
		watchStates.deleteAllOf(userId);
		foundEmails.deleteAllOf(userId);
		approvals.forget(userId);
		runs.endOpenOf(userId, Run.INTERRUPTED, Run.INTERRUPTED_REPLY, Instant.now());
		steps.deleteProgressOfUser(userId);
		progress.keepOnly(runs.findOpenIds());
		sessions.findByPrincipalName(userId.toString()).keySet().forEach(sessions::deleteById);
		return refreshToken.map(tokenClient::revoke).orElse(false);
	}

	/** Cancels access that was granted but is not wanted. */
	public void revokeUnused(String token) {
		if (!tokenClient.revoke(token)) {
			log.warn("Google did not confirm cancelling the access of a rejected account");
		}
	}

	/** The single connection of the app, also one that needs a new sign-in. */
	public Optional<OAuthCredential> current() {
		return credentials.findAll().stream().findFirst();
	}

}
