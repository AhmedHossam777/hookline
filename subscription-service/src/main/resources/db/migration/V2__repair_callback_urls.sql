-- The original registration code wrapped the URL prefix in angle brackets.
UPDATE subscriptions.targets
SET callback_url = translate(callback_url, '<>', '')
WHERE callback_url IN (
    '<http://127.0.0.1:8081/hooks/>warehouse',
    '<http://127.0.0.1:8081/hooks/>accounting'
);
