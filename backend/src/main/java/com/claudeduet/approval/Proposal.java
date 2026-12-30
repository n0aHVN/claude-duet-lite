package com.claudeduet.approval;

/** Something that a run prepared and that still needs a card: an email, or events. */
public sealed interface Proposal permits Draft, EventsDraft {
}
