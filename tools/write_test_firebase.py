"""Write a synthetic, nonfunctional Firebase config for build validation only."""
import json
from pathlib import Path
path = Path(__file__).resolve().parents[1] / 'app/google-services.json'
if path.exists():
    raise SystemExit('Refusing to overwrite an existing Firebase configuration')
path.write_text(json.dumps({
    'project_info': {'project_number': '123456789000', 'project_id': 'bridgee-example-build-only', 'storage_bucket': 'bridgee-example-build-only.appspot.com'},
    'client': [{'client_info': {'mobilesdk_app_id': '1:123456789000:android:0000000000000000000000', 'android_client_info': {'package_name': 'ai.bridgee.androidexampleapp'}},
                'api_key': [{'current_key': 'AIzaSyBuildOnlyNotARealFirebaseKey0000000'}]}],
    'configuration_version': '1'
}, indent=2) + '\n')
print('Synthetic build-only config written; it cannot validate Firebase delivery.')
