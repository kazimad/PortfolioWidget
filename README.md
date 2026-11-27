# PortfolioWidget

Android home screen widget with BTC and ETF quotes (CSPX, EUNA, IUAA, VWCE, VWRA) from Yahoo Finance.

- Widget: price and daily change, refreshed hourly (WorkManager), manual refresh button.
- App: change since a chosen date, position P/L, total in USD, comparison and per-asset charts.

Holdings are set in `app/src/main/java/com/portfoliowidget/data/Portfolio.kt`.

Build: `./gradlew :app:installDebug`
