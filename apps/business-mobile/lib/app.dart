import 'dart:convert';

import 'package:material_ui/material_ui.dart';
import 'package:mobile_scanner/mobile_scanner.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:taza_business/api.dart';

const pine = Color(0xFF183D35);
const pineDark = Color(0xFF102B25);
const paper = Color(0xFFF7F9F8);
const ink = Color(0xFF111715);
const muted = Color(0xFF4F605B);

class TazaApp extends StatefulWidget {
  const TazaApp({super.key});

  @override
  State<TazaApp> createState() => _TazaAppState();
}

class _TazaAppState extends State<TazaApp> {
  Session? session;
  bool ready = false;

  @override
  void initState() {
    super.initState();
    Session.load().then((value) {
      if (mounted) setState(() { session = value; ready = true; });
    });
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'TAZA Business',
      theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: pine), scaffoldBackgroundColor: paper, useMaterial3: true),
      darkTheme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: pine, brightness: Brightness.dark), scaffoldBackgroundColor: pineDark, useMaterial3: true),
      themeMode: session?.dark == true ? ThemeMode.dark : ThemeMode.light,
      home: !ready
          ? const Scaffold(body: Center(child: Text('TAZA')))
          : session?.accessToken == null
              ? LoginScreen(session: session ?? Session(), onSignedIn: (next) => setState(() => session = next))
              : (session!.memberships.length > 1 && session!.businessId == null)
                  ? BusinessSelectScreen(session: session!, onChosen: (next) => setState(() => session = next))
                  : HomeScreen(session: session!, onChanged: (next) => setState(() => session = next)),
    );
  }
}

class Session {
  Session({
    this.baseUrl = 'http://127.0.0.1:8080',
    this.accessToken,
    this.refreshToken,
    this.email,
    this.name,
    this.businessId,
    this.businessName,
    this.role,
    this.memberships = const [],
    this.dark = false,
  });

  String baseUrl;
  String? accessToken;
  String? refreshToken;
  String? email;
  String? name;
  String? businessId;
  String? businessName;
  String? role;
  List<Map<String, String>> memberships;
  bool dark;

  TazaApi api() => TazaApi(baseUrl: baseUrl, token: accessToken, businessId: businessId);

  static Future<Session> load() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getString('session');
    if (raw == null) return Session();
    final json = jsonDecode(raw) as Map<String, dynamic>;
    return Session(
      baseUrl: json['baseUrl'] as String? ?? 'http://127.0.0.1:8080',
      accessToken: json['accessToken'] as String?,
      refreshToken: json['refreshToken'] as String?,
      email: json['email'] as String?,
      name: json['name'] as String?,
      businessId: json['businessId'] as String?,
      businessName: json['businessName'] as String?,
      role: json['role'] as String?,
      dark: json['dark'] == true,
      memberships: ((json['memberships'] as List?) ?? []).map((item) => Map<String, String>.from(item as Map)).toList(),
    );
  }

  Future<void> save() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('session', jsonEncode({
      'baseUrl': baseUrl,
      'accessToken': accessToken,
      'refreshToken': refreshToken,
      'email': email,
      'name': name,
      'businessId': businessId,
      'businessName': businessName,
      'role': role,
      'dark': dark,
      'memberships': memberships,
    }));
  }

  Future<void> clearAuth() async {
    accessToken = null;
    refreshToken = null;
    businessId = null;
    await save();
  }
}

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key, required this.session, required this.onSignedIn});
  final Session session;
  final ValueChanged<Session> onSignedIn;

  @override
  State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final email = TextEditingController();
  final password = TextEditingController();
  final server = TextEditingController();
  String? error;
  bool busy = false;

  @override
  void initState() {
    super.initState();
    server.text = widget.session.baseUrl;
  }

  @override
  void dispose() {
    email.dispose();
    password.dispose();
    server.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    setState(() { busy = true; error = null; });
    widget.session.baseUrl = server.text.trim();
    final api = widget.session.api();
    try {
      final result = await api.post('/api/v1/auth/login', {'email': email.text.trim(), 'password': password.text}) as Map<String, dynamic>;
      widget.session.accessToken = result['accessToken'] as String;
      widget.session.refreshToken = result['refreshToken'] as String;
      final user = result['user'] as Map<String, dynamic>;
      widget.session.email = user['email'] as String?;
      widget.session.name = user['fullName'] as String?;
      widget.session.memberships = ((result['memberships'] as List?) ?? []).map((item) {
        final map = item as Map<String, dynamic>;
        return {'businessId': '${map['businessId']}', 'businessName': '${map['businessName']}', 'role': '${map['role']}'};
      }).toList();
      if (widget.session.memberships.length == 1) {
        widget.session.businessId = widget.session.memberships.first['businessId'];
        widget.session.businessName = widget.session.memberships.first['businessName'];
        widget.session.role = widget.session.memberships.first['role'];
      } else {
        widget.session.businessId = null;
      }
      await widget.session.save();
      widget.onSignedIn(widget.session);
    } on ApiException catch (caught) {
      setState(() => error = caught.message);
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(24),
          children: [
            const Text('TAZA', style: TextStyle(fontSize: 28, letterSpacing: 4, fontWeight: FontWeight.w700, color: pine)),
            const Text('THE FUTURE OF LOYALTY', style: TextStyle(fontSize: 11, letterSpacing: 1.4, color: muted)),
            const SizedBox(height: 28),
            const Text('Sign in', style: TextStyle(fontSize: 28, fontWeight: FontWeight.w600)),
            const SizedBox(height: 8),
            const Text('Staff use this app to scan a card. Customers do not install it. Billing stays on the web dashboard.', style: TextStyle(color: muted)),
            const SizedBox(height: 20),
            if (error != null) Text(error!, style: const TextStyle(color: Color(0xFF46252F))),
            TextField(controller: server, decoration: const InputDecoration(labelText: 'Server'), keyboardType: TextInputType.url),
            const SizedBox(height: 6),
            const Text('On an iPhone, use the computer address, for example http://192.168.1.20:8080. localhost is the phone itself.', style: TextStyle(fontSize: 12, color: muted)),
            TextField(controller: email, decoration: const InputDecoration(labelText: 'Email'), keyboardType: TextInputType.emailAddress),
            TextField(controller: password, decoration: const InputDecoration(labelText: 'Password'), obscureText: true),
            const SizedBox(height: 16),
            FilledButton(onPressed: busy ? null : submit, child: Text(busy ? 'Signing in' : 'Sign in')),
            TextButton(onPressed: () => Navigator.of(context).push(MaterialPageRoute(builder: (_) => ForgotScreen(session: widget.session))), child: const Text('Forgot password')),
          ],
        ),
      ),
    );
  }
}

class ForgotScreen extends StatefulWidget {
  const ForgotScreen({super.key, required this.session});
  final Session session;
  @override
  State<ForgotScreen> createState() => _ForgotScreenState();
}

class _ForgotScreenState extends State<ForgotScreen> {
  final email = TextEditingController();
  String? message;
  @override
  void dispose() { email.dispose(); super.dispose(); }
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Reset password')),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(children: [
          TextField(controller: email, decoration: const InputDecoration(labelText: 'Email')),
          const SizedBox(height: 12),
          FilledButton(onPressed: () async {
            try {
              await widget.session.api().post('/api/v1/auth/forgot-password', {'email': email.text.trim()});
              setState(() => message = 'If an account exists, a reset link was sent. It is not shown here.');
            } on ApiException catch (caught) {
              setState(() => message = caught.message);
            }
          }, child: const Text('Send reset link')),
          if (message != null) Padding(padding: const EdgeInsets.only(top: 12), child: Text(message!)),
        ]),
      ),
    );
  }
}

class BusinessSelectScreen extends StatelessWidget {
  const BusinessSelectScreen({super.key, required this.session, required this.onChosen});
  final Session session;
  final ValueChanged<Session> onChosen;
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Choose a business')),
      body: ListView(children: session.memberships.map((item) => ListTile(
        title: Text(item['businessName'] ?? ''),
        subtitle: Text((item['role'] ?? '').replaceAll('_', ' ')),
        onTap: () async {
          session.businessId = item['businessId'];
          session.businessName = item['businessName'];
          session.role = item['role'];
          await session.save();
          onChosen(session);
        },
      )).toList()),
    );
  }
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.session, required this.onChanged});
  final Session session;
  final ValueChanged<Session> onChanged;
  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  Map<String, dynamic>? subscription;
  String? error;

  @override
  void initState() {
    super.initState();
    load();
  }

  Future<void> load() async {
    try {
      final value = await widget.session.api().get('/api/v1/billing/subscription') as Map<String, dynamic>;
      if (mounted) setState(() { subscription = value; error = null; });
    } on ApiException catch (caught) {
      if (mounted) setState(() => error = caught.message);
    }
  }

  bool get allowed => subscription?['loyaltyOperationsAllowed'] == true;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: Text(widget.session.businessName ?? 'TAZA')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text(widget.session.name ?? '', style: const TextStyle(color: muted)),
          const SizedBox(height: 12),
          if (error != null) Text(error!),
          if (subscription != null) Card(child: ListTile(
            title: Text('${subscription!['planName']} · ${subscription!['status']}'),
            subtitle: Text(subscription!['message']?.toString() ?? ''),
          )),
          const SizedBox(height: 8),
          FilledButton(onPressed: () => open(allowed ? ScanScreen(session: widget.session) : SuspendedScreen(message: subscription?['message']?.toString())), child: const Text('Scan customer code')),
          const SizedBox(height: 8),
          OutlinedButton(onPressed: () => open(allowed ? ManualCodeScreen(session: widget.session) : SuspendedScreen(message: subscription?['message']?.toString())), child: const Text('Enter code')),
          OutlinedButton(onPressed: () => open(SearchScreen(session: widget.session, operationsAllowed: allowed)), child: const Text('Search customers')),
          OutlinedButton(onPressed: () => open(RewardsScreen(session: widget.session, operationsAllowed: allowed)), child: const Text('Rewards')),
          OutlinedButton(onPressed: () => open(HistoryScreen(session: widget.session)), child: const Text('Transactions')),
          OutlinedButton(onPressed: () => open(NotificationsScreen(session: widget.session)), child: const Text('Notifications')),
          OutlinedButton(onPressed: () => open(SettingsScreen(session: widget.session, onChanged: widget.onChanged)), child: const Text('Account settings')),
        ],
      ),
    );
  }

  void open(Widget screen) {
    Navigator.of(context).push(MaterialPageRoute(builder: (_) => screen)).then((_) => load());
  }
}

class SuspendedScreen extends StatelessWidget {
  const SuspendedScreen({super.key, this.message});
  final String? message;
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Subscription inactive')),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          const Text('Loyalty operations are paused', style: TextStyle(fontSize: 24, fontWeight: FontWeight.w600)),
          const SizedBox(height: 12),
          Text(message ?? 'The business subscription does not currently allow stamps or redemptions. Existing cards and history are kept.'),
          const SizedBox(height: 12),
          const Text('The owner restores access from the web dashboard after payment is confirmed. This app does not take payment and does not open a checkout page.', style: TextStyle(color: muted)),
        ]),
      ),
    );
  }
}

class FeatureLockedScreen extends StatelessWidget {
  const FeatureLockedScreen({super.key, required this.message});
  final String message;
  @override
  Widget build(BuildContext context) {
    return Scaffold(appBar: AppBar(title: const Text('Feature unavailable')), body: Padding(padding: const EdgeInsets.all(24), child: Text(message)));
  }
}

class ScanScreen extends StatefulWidget {
  const ScanScreen({super.key, required this.session});
  final Session session;
  @override
  State<ScanScreen> createState() => _ScanScreenState();
}

class _ScanScreenState extends State<ScanScreen> {
  bool handled = false;
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Scan')),
      body: MobileScanner(onDetect: (capture) {
        if (handled) return;
        final raw = capture.barcodes.isEmpty ? null : capture.barcodes.first.rawValue;
        if (raw == null || raw.isEmpty) return;
        handled = true;
        final code = extractCode(raw);
        Navigator.of(context).pushReplacement(MaterialPageRoute(builder: (_) => PurchaseScreen(session: widget.session, code: code)));
      }),
    );
  }
}

class ManualCodeScreen extends StatefulWidget {
  const ManualCodeScreen({super.key, required this.session});
  final Session session;
  @override
  State<ManualCodeScreen> createState() => _ManualCodeScreenState();
}

class _ManualCodeScreenState extends State<ManualCodeScreen> {
  final code = TextEditingController();
  @override
  void dispose() { code.dispose(); super.dispose(); }
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Enter code')),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(children: [
          TextField(controller: code, decoration: const InputDecoration(labelText: 'Customer code or enrollment link')),
          const SizedBox(height: 12),
          FilledButton(onPressed: () {
            Navigator.of(context).push(MaterialPageRoute(builder: (_) => PurchaseScreen(session: widget.session, code: extractCode(code.text))));
          }, child: const Text('Look up')),
        ]),
      ),
    );
  }
}

class PurchaseScreen extends StatefulWidget {
  const PurchaseScreen({super.key, required this.session, required this.code});
  final Session session;
  final String code;
  @override
  State<PurchaseScreen> createState() => _PurchaseScreenState();
}

class _PurchaseScreenState extends State<PurchaseScreen> {
  Map<String, dynamic>? card;
  String? error;
  final amount = TextEditingController(text: '6.50');
  bool busy = false;

  @override
  void initState() { super.initState(); resolve(); }
  @override
  void dispose() { amount.dispose(); super.dispose(); }

  Future<void> resolve() async {
    try {
      final value = await widget.session.api().post('/api/v1/loyalty/resolve', {'code': widget.code}) as Map<String, dynamic>;
      if (mounted) setState(() => card = value);
    } on ApiException catch (caught) {
      if (!mounted) return;
      if (caught.code == 'SUBSCRIPTION_INACTIVE') {
        Navigator.of(context).pushReplacement(MaterialPageRoute(builder: (_) => SuspendedScreen(message: caught.message)));
      } else {
        setState(() => error = caught.message);
      }
    }
  }

  Future<void> confirm() async {
    setState(() => busy = true);
    try {
      final minor = (double.parse(amount.text.replaceAll(',', '.')) * 100).round();
      final outcome = await widget.session.api().post('/api/v1/loyalty/purchases', {
        'code': widget.code,
        'amountMinor': minor,
        'idempotencyKey': DateTime.now().microsecondsSinceEpoch.toString(),
      }) as Map<String, dynamic>;
      if (!mounted) return;
      Navigator.of(context).pushReplacement(MaterialPageRoute(builder: (_) => ConfirmationScreen(outcome: outcome)));
    } on ApiException catch (caught) {
      setState(() => error = caught.message);
    } on FormatException {
      setState(() => error = 'Enter the purchase amount as a number.');
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final rewards = ((card?['rewards'] as List?) ?? []).cast<Map>();
    return Scaffold(
      appBar: AppBar(title: const Text('Customer')),
      body: card == null
          ? Center(child: error == null ? const CircularProgressIndicator() : Padding(padding: const EdgeInsets.all(24), child: Text(error!)))
          : ListView(padding: const EdgeInsets.all(20), children: [
              Text(card!['firstName']?.toString().isNotEmpty == true ? card!['firstName'].toString() : 'Customer', style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w600)),
              Text(card!['programName']?.toString() ?? '', style: const TextStyle(color: muted)),
              const SizedBox(height: 12),
              Text('${card!['stampBalance']} / ${card!['stampsRequired']}', style: const TextStyle(fontSize: 40, fontWeight: FontWeight.w700, color: pine)),
              Text(card!['rewardName']?.toString() ?? ''),
              const SizedBox(height: 16),
              TextField(controller: amount, decoration: const InputDecoration(labelText: 'Purchase amount (EUR)'), keyboardType: const TextInputType.numberWithOptions(decimal: true)),
              const SizedBox(height: 12),
              FilledButton(onPressed: busy ? null : confirm, child: const Text('Confirm visit')),
              if (error != null) Padding(padding: const EdgeInsets.only(top: 12), child: Text(error!)),
              const SizedBox(height: 16),
              const Text('Available rewards', style: TextStyle(fontWeight: FontWeight.w600)),
              if (rewards.isEmpty) const Text('None ready', style: TextStyle(color: muted)),
              ...rewards.map((reward) => ListTile(title: Text('${reward['name']}'), subtitle: Text('${reward['status']}'), trailing: TextButton(onPressed: () {
                Navigator.of(context).push(MaterialPageRoute(builder: (_) => RedeemScreen(session: widget.session, rewardId: '${reward['id']}', name: '${reward['name']}')));
              }, child: const Text('Redeem')))),
            ]),
    );
  }
}

class ConfirmationScreen extends StatelessWidget {
  const ConfirmationScreen({super.key, required this.outcome});
  final Map<String, dynamic> outcome;
  @override
  Widget build(BuildContext context) {
    final eligible = outcome['eligible'] == true;
    return Scaffold(
      appBar: AppBar(title: const Text('Confirmation')),
      body: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(eligible ? 'Stamp recorded' : 'Visit saved without a stamp', style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w600)),
          const SizedBox(height: 12),
          Text(eligible ? 'Balance ${outcome['stampBalance']}. Stamps issued ${outcome['stampsIssued']}.' : 'Reason: ${outcome['rejectionReason']}'),
          const SizedBox(height: 12),
          const Text('The wallet update is queued after the stamp. A wallet delay does not undo this visit. This device does not stamp while offline.', style: TextStyle(color: muted)),
          const SizedBox(height: 20),
          FilledButton(onPressed: () => Navigator.of(context).popUntil((route) => route.isFirst), child: const Text('Done')),
        ]),
      ),
    );
  }
}

class SearchScreen extends StatefulWidget {
  const SearchScreen({super.key, required this.session, required this.operationsAllowed});
  final Session session;
  final bool operationsAllowed;
  @override
  State<SearchScreen> createState() => _SearchScreenState();
}

class _SearchScreenState extends State<SearchScreen> {
  final query = TextEditingController();
  List<dynamic> results = [];
  String? error;
  @override
  void dispose() { query.dispose(); super.dispose(); }
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Customers')),
      body: Column(children: [
        Padding(padding: const EdgeInsets.all(16), child: TextField(controller: query, decoration: const InputDecoration(labelText: 'Name, email, or code'), onSubmitted: (_) => search())),
        if (error != null) Text(error!),
        Expanded(child: ListView(children: results.map((item) {
          final customer = item as Map<String, dynamic>;
          return ListTile(
            title: Text(customer['firstName']?.toString().isNotEmpty == true ? customer['firstName'].toString() : 'Customer'),
            subtitle: Text(customer['publicCode']?.toString() ?? ''),
            onTap: widget.operationsAllowed ? () => Navigator.of(context).push(MaterialPageRoute(builder: (_) => PurchaseScreen(session: widget.session, code: customer['publicCode'].toString()))) : null,
          );
        }).toList())),
      ]),
    );
  }

  Future<void> search() async {
    try {
      final value = await widget.session.api().get('/api/v1/customers?query=${Uri.encodeQueryComponent(query.text)}') as List<dynamic>;
      setState(() { results = value; error = null; });
    } on ApiException catch (caught) {
      setState(() => error = caught.message);
    }
  }
}

class RewardsScreen extends StatefulWidget {
  const RewardsScreen({super.key, required this.session, required this.operationsAllowed});
  final Session session;
  final bool operationsAllowed;
  @override
  State<RewardsScreen> createState() => _RewardsScreenState();
}

class _RewardsScreenState extends State<RewardsScreen> {
  List<dynamic> rewards = [];
  String? error;
  @override
  void initState() { super.initState(); load(); }
  Future<void> load() async {
    try {
      final value = await widget.session.api().get('/api/v1/rewards') as List<dynamic>;
      if (mounted) setState(() => rewards = value);
    } on ApiException catch (caught) {
      if (mounted) setState(() => error = caught.message);
    }
  }
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Rewards')),
      body: error != null ? Padding(padding: const EdgeInsets.all(24), child: Text(error!)) : ListView(children: rewards.map((item) {
        final reward = item as Map<String, dynamic>;
        return ListTile(
          title: Text('${reward['name']}'),
          subtitle: Text('${reward['status']}'),
          trailing: reward['status'] == 'AVAILABLE' && widget.operationsAllowed ? TextButton(onPressed: () => Navigator.of(context).push(MaterialPageRoute(builder: (_) => RedeemScreen(session: widget.session, rewardId: '${reward['id']}', name: '${reward['name']}'))).then((_) => load()), child: const Text('Redeem')) : null,
        );
      }).toList()),
    );
  }
}

class RedeemScreen extends StatefulWidget {
  const RedeemScreen({super.key, required this.session, required this.rewardId, required this.name});
  final Session session;
  final String rewardId;
  final String name;
  @override
  State<RedeemScreen> createState() => _RedeemScreenState();
}

class _RedeemScreenState extends State<RedeemScreen> {
  String? message;
  Future<void> redeem() async {
    try {
      await widget.session.api().post('/api/v1/loyalty/redemptions', {'rewardId': widget.rewardId, 'idempotencyKey': DateTime.now().microsecondsSinceEpoch.toString()});
      setState(() => message = 'Redeemed once. A second attempt is rejected.');
    } on ApiException catch (caught) {
      if (caught.code == 'FEATURE_UNAVAILABLE' && mounted) {
        Navigator.of(context).push(MaterialPageRoute(builder: (_) => FeatureLockedScreen(message: caught.message)));
      } else {
        setState(() => message = caught.message);
      }
    }
  }
  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Redeem')),
      body: Padding(padding: const EdgeInsets.all(24), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(widget.name, style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w600)),
        const SizedBox(height: 12),
        const Text('Confirm only when the customer is receiving the reward.'),
        const SizedBox(height: 16),
        FilledButton(onPressed: redeem, child: const Text('Confirm redemption')),
        if (message != null) Padding(padding: const EdgeInsets.only(top: 12), child: Text(message!)),
      ])),
    );
  }
}

class HistoryScreen extends StatefulWidget {
  const HistoryScreen({super.key, required this.session});
  final Session session;
  @override
  State<HistoryScreen> createState() => _HistoryScreenState();
}

class _HistoryScreenState extends State<HistoryScreen> {
  List<dynamic> rows = [];
  String? error;
  @override
  void initState() { super.initState(); load(); }
  Future<void> load() async {
    try {
      final value = await widget.session.api().get('/api/v1/loyalty/transactions') as List<dynamic>;
      if (mounted) setState(() => rows = value);
    } on ApiException catch (caught) {
      if (mounted) setState(() => error = caught.message);
    }
  }
  @override
  Widget build(BuildContext context) {
    return Scaffold(appBar: AppBar(title: const Text('Transactions')), body: error != null ? Text(error!) : ListView(children: rows.map((item) {
      final row = item as Map<String, dynamic>;
      return ListTile(title: Text('${row['type']} · ${row['stampsDelta']}'), subtitle: Text(row['note']?.toString() ?? row['createdAt']?.toString() ?? ''));
    }).toList()));
  }
}

class NotificationsScreen extends StatefulWidget {
  const NotificationsScreen({super.key, required this.session});
  final Session session;
  @override
  State<NotificationsScreen> createState() => _NotificationsScreenState();
}

class _NotificationsScreenState extends State<NotificationsScreen> {
  List<dynamic> rows = [];
  @override
  void initState() { super.initState(); widget.session.api().get('/api/v1/notifications').then((value) { if (mounted && value is List) setState(() => rows = value); }); }
  @override
  Widget build(BuildContext context) {
    return Scaffold(appBar: AppBar(title: const Text('Notifications')), body: rows.isEmpty ? const Center(child: Text('No notifications')) : ListView(children: rows.map((item) {
      final row = item as Map<String, dynamic>;
      return ListTile(title: Text('${row['title']}'), subtitle: Text('${row['body']}'));
    }).toList()));
  }
}

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key, required this.session, required this.onChanged});
  final Session session;
  final ValueChanged<Session> onChanged;
  @override
  Widget build(BuildContext context) {
    final server = TextEditingController(text: session.baseUrl);
    return Scaffold(
      appBar: AppBar(title: const Text('Account')),
      body: ListView(padding: const EdgeInsets.all(20), children: [
        Text(session.email ?? ''),
        Text(session.role?.replaceAll('_', ' ') ?? '', style: const TextStyle(color: muted)),
        const SizedBox(height: 12),
        TextField(controller: server, decoration: const InputDecoration(labelText: 'Server')),
        const SizedBox(height: 8),
        FilledButton(onPressed: () async { session.baseUrl = server.text.trim(); await session.save(); onChanged(session); }, child: const Text('Save server')),
        const SizedBox(height: 12),
        const Text('Subscriptions, invoices, and plan changes are handled in the business web dashboard. App Store and Play billing rules should be reviewed before this app links to an external payment page. It does not.', style: TextStyle(color: muted)),
        const SizedBox(height: 12),
        OutlinedButton(onPressed: () async { session.dark = !session.dark; await session.save(); onChanged(session); }, child: Text(session.dark ? 'Use light theme' : 'Use dark theme')),
        TextButton(onPressed: () async {
          final navigator = Navigator.of(context);
          await session.clearAuth();
          onChanged(session);
          navigator.popUntil((route) => route.isFirst);
        }, child: const Text('Sign out')),
      ]),
    );
  }
}
