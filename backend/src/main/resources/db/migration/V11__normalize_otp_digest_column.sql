ALTER TABLE feedconnect.otp_challenges
    ALTER COLUMN code_digest TYPE VARCHAR(64)
    USING rtrim(code_digest)::VARCHAR(64);
