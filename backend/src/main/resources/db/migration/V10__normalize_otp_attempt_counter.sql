ALTER TABLE feedconnect.otp_challenges
    ALTER COLUMN attempt_count TYPE INTEGER USING attempt_count::INTEGER;
