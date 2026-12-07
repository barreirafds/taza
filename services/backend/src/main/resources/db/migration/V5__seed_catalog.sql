-- Commercial catalog. implementation_status is independent of which plans purchase a feature.
INSERT INTO feature_catalog (feature_key, name, description, implementation_status) VALUES
('wallet.apple', 'Apple Wallet', 'Add loyalty cards to Apple Wallet.', 'AVAILABLE'),
('wallet.google', 'Google Wallet', 'Add loyalty cards to Google Wallet.', 'AVAILABLE'),
('loyalty.stamps', 'Stamp loyalty', 'Stamp-based loyalty programs.', 'AVAILABLE'),
('loyalty.points', 'Points loyalty', 'Points-based loyalty programs.', 'COMING_SOON'),
('loyalty.spending', 'Spending loyalty', 'Spending-based rewards.', 'COMING_SOON'),
('branding.custom_logo', 'Custom logo', 'Merchant logo on the card designer and enrollment page.', 'AVAILABLE'),
('branding.custom_colors', 'Custom colors', 'Merchant colors on the card designer and enrollment page.', 'AVAILABLE'),
('branding.custom_stamp_icons', 'Custom stamp graphics', 'Stamp icon selection in the card designer.', 'AVAILABLE'),
('branding.white_label', 'Reduced TAZA branding', 'Hides optional TAZA chrome on enrollment and the customer portal. Wallet passes still follow Apple and Google issuer rules.', 'AVAILABLE'),
('marketing.welcome_reward', 'Welcome stamps', 'Grant stamps when a customer enrolls.', 'AVAILABLE'),
('marketing.double_stamps', 'Double stamps', 'Campaign multiplier on qualifying purchases.', 'AVAILABLE'),
('marketing.happy_hour', 'Happy hour', 'Time-window stamp multiplier in the merchant timezone.', 'AVAILABLE'),
('marketing.birthday_rewards', 'Birthday rewards', 'Birthday reward campaigns.', 'COMING_SOON'),
('marketing.seasonal', 'Seasonal campaigns', 'Seasonal campaign scheduling beyond the completed campaign types.', 'COMING_SOON'),
('marketing.referrals', 'Referrals', 'Referral rewards.', 'COMING_SOON'),
('marketing.customer_recovery', 'Customer recovery', 'Inactive customer recovery campaigns.', 'COMING_SOON'),
('marketing.vip', 'VIP levels', 'VIP membership levels.', 'COMING_SOON'),
('marketing.automated', 'Automated campaigns', 'Automated marketing campaign sends.', 'COMING_SOON'),
('marketing.promotional_notifications', 'Promotional notifications', 'Promotional messages to customers who have granted marketing consent.', 'COMING_SOON'),
('analytics.basic', 'Basic analytics', 'Overview totals for the loyalty program.', 'AVAILABLE'),
('analytics.advanced', 'Advanced analytics', 'Time series and location breakdowns.', 'AVAILABLE'),
('analytics.scheduled_reports', 'Scheduled reports', 'Scheduled report delivery.', 'COMING_SOON'),
('analytics.export', 'CSV export', 'Export transactions as CSV.', 'AVAILABLE'),
('locations.multiple', 'Multiple locations', 'More than one business location.', 'AVAILABLE'),
('locations.cross_program', 'Cross-location programs', 'A loyalty program that applies at every location.', 'AVAILABLE'),
('staff.custom_permissions', 'Employee permissions', 'Per-employee permission flags.', 'AVAILABLE'),
('support.priority', 'Priority support', 'Priority support cases.', 'AVAILABLE');

INSERT INTO subscription_plans (id, code, name, description, monthly_price_minor, yearly_price_minor, currency, trial_days, active, sort_order, created_at, updated_at) VALUES
('10000000-0000-4000-8000-000000000001', 'ESSENTIAL', 'Essential', 'One location and one stamp program for a single site.', 1499, 14990, 'EUR', 14, TRUE, 1, now(), now()),
('10000000-0000-4000-8000-000000000002', 'PRO', 'Pro', 'Branding, campaigns, and a larger team.', 2999, 29990, 'EUR', 14, TRUE, 2, now(), now()),
('10000000-0000-4000-8000-000000000003', 'BUSINESS', 'Business', 'Multiple locations and the full commercial catalog.', 5999, 59990, 'EUR', 14, TRUE, 3, now(), now());

-- Essential features
INSERT INTO plan_features (plan_id, feature_key, enabled)
SELECT '10000000-0000-4000-8000-000000000001', feature_key,
       feature_key IN (
         'wallet.apple', 'wallet.google', 'loyalty.stamps', 'analytics.basic'
       )
FROM feature_catalog;

-- Pro = Essential plus branding, completed campaigns, analytics, permissions
INSERT INTO plan_features (plan_id, feature_key, enabled)
SELECT '10000000-0000-4000-8000-000000000002', feature_key,
       feature_key IN (
         'wallet.apple', 'wallet.google', 'loyalty.stamps', 'analytics.basic',
         'branding.custom_logo', 'branding.custom_colors', 'branding.custom_stamp_icons',
         'loyalty.points', 'loyalty.spending',
         'marketing.welcome_reward', 'marketing.double_stamps', 'marketing.happy_hour',
         'marketing.birthday_rewards', 'marketing.seasonal', 'marketing.promotional_notifications',
         'analytics.advanced', 'analytics.export', 'staff.custom_permissions'
       )
FROM feature_catalog;

-- Business = every catalog feature commercially enabled
INSERT INTO plan_features (plan_id, feature_key, enabled)
SELECT '10000000-0000-4000-8000-000000000003', feature_key, TRUE
FROM feature_catalog;

INSERT INTO plan_limits (plan_id, limit_key, limit_value) VALUES
('10000000-0000-4000-8000-000000000001', 'programs.active', 1),
('10000000-0000-4000-8000-000000000001', 'staff.employees', 2),
('10000000-0000-4000-8000-000000000001', 'locations.active', 1),
('10000000-0000-4000-8000-000000000001', 'marketing.messages_per_month', 0),
('10000000-0000-4000-8000-000000000001', 'wallet.updates_per_month', 2000),
('10000000-0000-4000-8000-000000000002', 'programs.active', 3),
('10000000-0000-4000-8000-000000000002', 'staff.employees', 5),
('10000000-0000-4000-8000-000000000002', 'locations.active', 1),
('10000000-0000-4000-8000-000000000002', 'marketing.messages_per_month', 500),
('10000000-0000-4000-8000-000000000002', 'wallet.updates_per_month', 20000),
('10000000-0000-4000-8000-000000000003', 'programs.active', 100),
('10000000-0000-4000-8000-000000000003', 'staff.employees', 20),
('10000000-0000-4000-8000-000000000003', 'locations.active', 5),
('10000000-0000-4000-8000-000000000003', 'marketing.messages_per_month', 5000),
('10000000-0000-4000-8000-000000000003', 'wallet.updates_per_month', 100000);
