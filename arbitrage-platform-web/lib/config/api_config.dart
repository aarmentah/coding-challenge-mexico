class ApiConfig {
  /// Host público del Droplet, sin barra final.
  /// Build prod directo (puertos abiertos):
  ///   flutter build web --dart-define=API_HOST=http://164.92.xxx.xxx
  /// Build con Nginx mismo origen (URLs relativas):
  ///   flutter build web   (sin API_HOST)
  static const String apiHost = String.fromEnvironment('API_HOST', defaultValue: '');

  ApiConfig({
    String? simulationBaseUrl,
    String? approvalBaseUrl,
    String? arbitrageBaseUrl,
    String? binanceBaseUrl,
    String? krakenBaseUrl,
    String? coinbaseBaseUrl,
    this.requestTimeout = const Duration(seconds: 5),
  })  : simulationBaseUrl = simulationBaseUrl ?? _hostPort(apiHost, 8084),
        approvalBaseUrl = approvalBaseUrl ?? _hostPort(apiHost, 8086),
        arbitrageBaseUrl = arbitrageBaseUrl ?? _hostPort(apiHost, 8083),
        binanceBaseUrl = binanceBaseUrl ?? _hostPort(apiHost, 8081),
        krakenBaseUrl = krakenBaseUrl ?? _hostPort(apiHost, 8082),
        coinbaseBaseUrl = coinbaseBaseUrl ?? _hostPort(apiHost, 8085);

  final String simulationBaseUrl;
  final String approvalBaseUrl;
  final String arbitrageBaseUrl;
  final String binanceBaseUrl;
  final String krakenBaseUrl;
  final String coinbaseBaseUrl;
  final Duration requestTimeout;

  /// Vacío = URLs relativas (/simulation/...). Con host = http://IP:8084
  static String _hostPort(String host, int port) {
    if (host.isEmpty) return '';
    final normalized =
        host.endsWith('/') ? host.substring(0, host.length - 1) : host;
    return '$normalized:$port';
  }
}
