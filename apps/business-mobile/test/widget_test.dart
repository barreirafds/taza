import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:taza_business/api.dart';
import 'package:taza_business/app.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('enrollment links reduce to the public code', () {
    expect(extractCode('http://localhost:5176/enroll/crocante-lunch?src=qr'), 'crocante-lunch');
    expect(extractCode('CROCANTEDEMOCARD01'), 'CROCANTEDEMOCARD01');
  });

  testWidgets('sign in explains how to reach the server from an iPhone', (tester) async {
    SharedPreferences.setMockInitialValues({});
    await tester.pumpWidget(const TazaApp());
    await tester.pumpAndSettle();
    expect(find.text('TAZA'), findsOneWidget);
    expect(find.text('Sign in'), findsWidgets);
    expect(find.textContaining('iPhone'), findsOneWidget);
  });
}
