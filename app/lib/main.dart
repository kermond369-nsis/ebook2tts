import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'shell/app_shell.dart';
import 'theme/tokens.dart';

/// 应用入口（单一模式：在线多引擎 + 系统自带 TTS 兜底）。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const ProviderScope(child: Ebook2TtsApp()));
}

class Ebook2TtsApp extends StatelessWidget {
  const Ebook2TtsApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '书声',
      debugShowCheckedModeBanner: false,
      theme: Tokens.theme(),
      home: const AppShell(),
    );
  }
}
