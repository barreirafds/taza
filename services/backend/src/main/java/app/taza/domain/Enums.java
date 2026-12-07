package app.taza.domain;

public final class Enums {
    private Enums() {}

    public enum PlatformRole { PLATFORM_ADMIN }

    public enum AccountStatus { ACTIVE, DISABLED }

    public enum MembershipRole { BUSINESS_OWNER, BUSINESS_MANAGER, EMPLOYEE }

    public enum MembershipStatus { ACTIVE, DISABLED }

    public enum BusinessStatus { ACTIVE, SUSPENDED }

    public enum LocationStatus { ACTIVE, DISABLED }

    public enum ProgramType { STAMPS, POINTS, SPENDING }

    public enum ProgramStatus { DRAFT, ACTIVE, PAUSED, ARCHIVED }

    public enum ResetBehavior { ROLLOVER, RESET }

    public enum CardStatus { ACTIVE, BLOCKED }

    public enum TransactionType { STAMP_EARNED, WELCOME_STAMP, STAMP_ADJUSTED, REWARD_EARNED, REWARD_REDEEMED, REWARD_EXPIRED }

    public enum RewardStatus { AVAILABLE, REDEEMED, EXPIRED }

    public enum SubscriptionStatus { TRIALING, ACTIVE, PAST_DUE, UNPAID, CANCELED, INCOMPLETE, INCOMPLETE_EXPIRED, PAUSED }

    public enum BillingInterval { MONTHLY, YEARLY }

    public enum ImplementationStatus { AVAILABLE, COMING_SOON }

    public enum CampaignType {
        WELCOME_REWARD, DOUBLE_STAMPS, HAPPY_HOUR, BIRTHDAY_REWARD, SEASONAL, CUSTOMER_RECOVERY, REFERRAL, VIP
    }

    public enum CampaignStatus { DRAFT, ACTIVE, PAUSED, ENDED }

    public enum Audience { ALL_CUSTOMERS, MARKETING_CONSENT }

    public enum WalletProviderType { APPLE, GOOGLE }

    public enum WalletSyncStatus { PENDING, SYNCED, MOCK, FAILED, DEFERRED }

    public enum OutboxStatus { PENDING, PROCESSING, DONE, FAILED }

    public enum BillingEventStatus { PROCESSING, PROCESSED, FAILED, IGNORED }

    public enum CheckoutSessionStatus { OPEN, COMPLETE, EXPIRED }

    public enum BillingProvider { STRIPE, MOCK }

    public enum ConsentPurpose { MARKETING_EMAIL }

    public enum SupportStatus { OPEN, CLOSED }

    public enum SupportPriority { STANDARD, PRIORITY }

    public enum ReferralStatus { PENDING }
}
