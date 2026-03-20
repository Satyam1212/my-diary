ALTER TABLE reactions
DROP CONSTRAINT unique_reaction;

ALTER TABLE reactions
ADD CONSTRAINT unique_user_entry_reaction
UNIQUE (entry_id, reactor_id);

ALTER TABLE reactions
RENAME COLUMN reactor_id TO user_id;

DROP INDEX idx_reactions_reactor_id;

CREATE INDEX idx_reactions_user_id ON reactions(user_id);