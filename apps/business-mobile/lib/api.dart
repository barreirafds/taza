import 'dart:convert';

import 'package:http/http.dart' as http;

class ApiException implements Exception {
  ApiException(this.message, {this.code, this.status});
  final String message;
  final String? code;
  final int? status;

  @override
  String toString() => message;
}

String extractCode(String raw) {
  var value = raw.trim();
  if (value.startsWith('http')) {
    final slash = value.lastIndexOf('/');
    if (slash >= 0) {
      value = value.substring(slash + 1);
    }
  }
  final query = value.indexOf('?');
  if (query >= 0) {
    value = value.substring(0, query);
  }
  return value;
}

class TazaApi {
  TazaApi({required this.baseUrl, this.token, this.businessId});

  String baseUrl;
  String? token;
  String? businessId;

  Map<String, String> get _headers => {
        'Content-Type': 'application/json',
        if (token != null) 'Authorization': 'Bearer $token',
        'X-Business-Id': ?businessId,
      };

  Future<dynamic> get(String path) => _send('GET', path);
  Future<dynamic> post(String path, [Map<String, dynamic>? body]) => _send('POST', path, body);

  Future<dynamic> _send(String method, String path, [Map<String, dynamic>? body]) async {
    final uri = Uri.parse('${baseUrl.replaceAll(RegExp(r'/$'), '')}$path');
    late http.Response response;
    try {
      final request = http.Request(method, uri)..headers.addAll(_headers);
      if (body != null) {
        request.body = jsonEncode(body);
      }
      response = await http.Response.fromStream(await request.send());
    } on Exception {
      throw ApiException('Could not reach the server at $baseUrl.');
    }
    if (response.statusCode == 204 || response.body.isEmpty) {
      if (response.statusCode >= 400) {
        throw ApiException('Request failed.', status: response.statusCode);
      }
      return null;
    }
    final decoded = jsonDecode(response.body);
    if (response.statusCode >= 400) {
      final error = decoded is Map ? decoded['error'] : null;
      final message = error is Map ? error['message']?.toString() : 'Request failed.';
      final code = error is Map ? error['code']?.toString() : null;
      throw ApiException(message ?? 'Request failed.', code: code, status: response.statusCode);
    }
    return decoded;
  }
}
