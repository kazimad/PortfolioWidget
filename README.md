# PortfolioWidget

Android home screen widget with BTC and ETF quotes (CSPX, EUNA, IUAA, VWCE, VWRA) from Yahoo Finance.

- Widget: price and daily change, refreshed hourly (WorkManager), manual refresh button.
- App: price change since a chosen date, comparison and per-asset charts.

Tracked symbols are set in `app/src/main/java/com/portfoliowidget/data/Portfolio.kt`.

Build: `./gradlew :app:installDebug`
