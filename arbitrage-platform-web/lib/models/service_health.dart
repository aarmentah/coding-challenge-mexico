class ServiceHealth {
  const ServiceHealth({
    required this.name,
    required this.isOnline,
    this.url,
  });

  final String name;
  final bool isOnline;
  final String? url;
}
