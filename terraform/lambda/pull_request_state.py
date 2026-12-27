"""Tells the state machine whether a pull request with a correction was merged. Asks the public API of GitHub, so it needs no key."""
import json
import urllib.request

URL = "https://api.github.com/repos/cezarykluczynski/stapi/pulls/%d"


def handler(event, context):
    request = urllib.request.Request(URL % int(event["number"]), headers={
        "Accept": "application/vnd.github+json",
        "User-Agent": "stapi-etl",
        "X-GitHub-Api-Version": "2022-11-28",
    })
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            pull_request = json.load(response)
    except (OSError, ValueError) as error:
        # without a key, GitHub limits requests by address, and AWS shares addresses between customers; the next check can work
        print("GitHub did not answer: %s" % error)
        return {"state": "unknown"}
    if pull_request["state"] == "open":
        return {"state": "open"}
    # merged into another branch, the correction would not be used
    merged = pull_request["merged"] and pull_request["base"]["ref"] == "master"
    return {"state": "merged" if merged else "closed"}
