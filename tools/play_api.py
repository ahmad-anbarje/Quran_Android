# Signs in to Google Play's APIs with the service account key named by playKey in keystore.properties.
import os
import google_auth_httplib2, httplib2
from google.oauth2 import service_account
from googleapiclient.discovery import build

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
PACKAGE = 'com.readqurantoday.quran'


def _creds(scope):
    props = dict(line.split('=', 1) for line in open(os.path.join(ROOT, 'keystore.properties'), encoding='utf-8')
                 if '=' in line and not line.lstrip().startswith('#'))
    key = props.get('playKey', '').strip()
    if not key or not os.path.exists(key):
        raise SystemExit('playKey in keystore.properties must name the Play service account key file')
    return service_account.Credentials.from_service_account_file(key, scopes=[scope])


def publisher():
    """The publishing API: releases, store listing, reviews."""
    # Play answers a bundle's last chunk only once it is processed, well past the default 60 s
    raw = httplib2.Http(timeout=600)
    raw.redirect_codes = raw.redirect_codes - {308}  # 308 means "send the next chunk", as googleapiclient's build_http sets
    http = google_auth_httplib2.AuthorizedHttp(_creds('https://www.googleapis.com/auth/androidpublisher'), http=raw)
    return build('androidpublisher', 'v3', http=http, cache_discovery=False)


def reporting():
    """The reporting API: crash and ANR rates and error clusters (Android vitals)."""
    creds = _creds('https://www.googleapis.com/auth/playdeveloperreporting')
    return build('playdeveloperreporting', 'v1beta1', credentials=creds, cache_discovery=False)
