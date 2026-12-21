# Shows the app's Android vitals from Google Play: crash and ANR rates by day, and the most frequent errors.
# Usage: python tools/play_vitals.py [--days 28]
import argparse, datetime
from play_api import PACKAGE, reporting

ask = argparse.ArgumentParser()
ask.add_argument('--days', type=int, default=28)
args = ask.parse_args()

app = f'apps/{PACKAGE}'
BAD = {'crash': '1.09%', 'anr': '0.47%'}  # Play's bad-behaviour thresholds
vitals = reporting().vitals()


def day(d):
    return {'year': d.year, 'month': d.month, 'day': d.day}


def rates(metric_set, rate):
    # The newest day Play has finished counting, from the metric set's own freshness
    meta = metric_set.get(name=f'{app}/{rate}RateMetricSet').execute()
    end = next(f['latestEndTime'] for f in meta['freshnessInfo']['freshnesses'] if f['aggregationPeriod'] == 'DAILY')
    last = datetime.date(end['year'], end['month'], end['day'])
    first = last - datetime.timedelta(days=args.days)
    rows = metric_set.query(name=f'{app}/{rate}RateMetricSet', body={
        'timelineSpec': {'aggregationPeriod': 'DAILY', 'startTime': {**day(first), 'timeZone': {'id': 'America/Los_Angeles'}},
                         'endTime': {**day(last), 'timeZone': {'id': 'America/Los_Angeles'}}},
        'metrics': [f'{rate}Rate', 'distinctUsers'],
    }).execute().get('rows', [])
    print(f'\n{rate} rate, {first} to {last} (Play flags an app over {BAD[rate]}):')
    for row in rows:
        when = row['startTime']
        got = {m['metric']: m.get('decimalValue', {}).get('value', '0') for m in row['metrics']}
        print(f"  {when['year']}-{when['month']:02}-{when['day']:02}  {float(got[f'{rate}Rate']) * 100:5.2f}%"
              f"  of {got['distinctUsers']} users")
    if not rows:
        print('  no data: too few users for Play to report')


rates(vitals.crashrate(), 'crash')
rates(vitals.anrrate(), 'anr')

issues = vitals.errors().issues().search(parent=app, pageSize=10).execute()
print('\nMost frequent errors:')
for issue in issues.get('errorIssues', []):
    print(f"  {issue.get('type', '?'):5} ×{issue.get('errorReportCount', '?'):>5}  {issue.get('cause', '')[:110]}")
    if issue.get('location'):
        print(f"          at {issue['location'][:110]}")
if not issues.get('errorIssues'):
    print('  none')
