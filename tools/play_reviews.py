# Lists the app's recent Google Play reviews (Play gives those of the last 7 days), or replies to one.
# Usage: python tools/play_reviews.py
#        python tools/play_reviews.py --reply REVIEW_ID "reply text"
import argparse, datetime
from play_api import PACKAGE, publisher

ask = argparse.ArgumentParser()
ask.add_argument('--reply', nargs=2, metavar=('REVIEW_ID', 'TEXT'))
args = ask.parse_args()

reviews = publisher().reviews()

if args.reply:
    review_id, text = args.reply
    reviews.reply(packageName=PACKAGE, reviewId=review_id, body={'replyText': text}).execute()
    print('replied to', review_id)
    raise SystemExit

page = reviews.list(packageName=PACKAGE, maxResults=100, translationLanguage='en').execute()
for review in page.get('reviews', []):
    said, answer = None, None
    for comment in review['comments']:
        said = comment.get('userComment', said)
        answer = comment.get('developerComment', answer)
    when = datetime.datetime.fromtimestamp(int(said['lastModified']['seconds'])).date()
    print(f"\n{review['reviewId']}  {'★' * said['starRating']}{'☆' * (5 - said['starRating'])}  {when}  "
          f"{review.get('authorName', '')}  [{said.get('reviewerLanguage', '?')}]  app {said.get('appVersionName', '?')}"
          f"  {said.get('deviceMetadata', {}).get('productName', '')}")
    print('  ' + said.get('originalText', said['text']).strip())
    if said.get('originalText'):
        print('  (en) ' + said['text'].strip())
    print('  reply: ' + answer['text'].strip() if answer else '  no reply yet')
if not page.get('reviews'):
    print('no reviews in the last 7 days')
