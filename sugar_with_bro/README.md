# Project scripts and image prediction tests

This folder was previously named `scripts`. The former `sugar_with_bro` HTML
WebSocket client now lives in `../websocket_test_bench`.

## Primary tests: image -> existing model -> prediction

From the project root:

```powershell
npm.cmd test
# Equivalent:
npm.cmd run test:model
```

The suite decodes 36 real labeled PNG images, calls the existing Java
`AslPredictor.predict(image)` on the deployed CUDA model, and asserts that each
predicted label equals its expected label. Each image is a separate JUnit dynamic
test. The console prints filename, expected label, actual prediction, confidence,
and PASS/FAIL. Prediction confidence is reported; it is not used to hide errors.
A wrong prediction fails that test and makes the command return a nonzero status.

No training, checkpoint replacement, metadata updates, or frontend build occurs.
SHA-256 checks verify that the model, labels, and metadata remain unchanged.

Requirements: Node.js, JDK 21+, compatible NVIDIA GPU/CUDA runtime (the existing
backend uses CUDA 11.6), and Maven dependencies. The backend Maven wrapper is
included; first use needs internet. No running application, camera, or database
is required. This default command requires CUDA; it does not silently use CPU.

## Exact cases and provenance

`tests/fixtures/cases.tsv` lists all 36 image files, expected labels, SHA-256 hashes,
and original source paths. `tests/fixtures/provenance.json` records selection and
source manifest/model hashes. Fixture images are under `tests/fixtures/images/`.

Selection is fixed: the first existing held-out test manifest row for each class
`0-9` and `A-Z`, selected before inference. These are existing padded hand crops
from the grouped test split, not new webcam captures. They are copied into this
test folder without changing their content. No images were selected or removed
based on whether predictions pass. All 36 selected images had successful existing
offline detection. The selected first rows all belong to acquisition group P9. Their SHA-256 hashes
do not overlap the training or fine-tuning manifests. The 36-image result is a
small classification check, not a
full-dataset accuracy estimate or an evaluation of live hand detection.

Test code: `tests/model/java/com/coffeewithbro/tests/ImagePredictionTest.java`.
`model-tests-pom.xml` reuses the backend dependency versions and CUDA profile,
compiles existing backend source into this folder's target directory, and runs
only these image tests. It does not modify backend source.

## Output

- `target/model-tests/test-output.txt`: complete Maven console output.
- `target/model-tests/predictions.csv`: actual label/confidence and PASS/FAIL per image.
- `target/model-tests/summary.txt`: correct/incorrect totals and sample accuracy.
- `target/model-tests/surefire-reports/`: JUnit text/XML results, including failures.

`target/test-output.txt` also contains the latest primary image-test output.
Results from the earlier dictionary/transcript run are saved separately at
`target/secondary/test-output.txt`.

Verified on 25 November 2026 using CUDA:

```text
Images: 36, correct: 29, incorrect: 7, accuracy: 80.56%
Tests run: 36, Failures: 7, Errors: 0, Skipped: 0
BUILD FAILURE
```

Misclassifications: D -> M, G -> P, K -> 2, M -> 0, V -> 2, W -> 6,
X -> M. These failures represent actual model predictions and were retained.
The command exits with status 1 because seven expected-label assertions failed.

## Secondary tests

The previous 25 dictionary HTTP/service and transcript stabilization tests remain
available separately:

```powershell
npm.cmd run test:secondary
npm.cmd run test:secondary -- -Dtest=DictionaryTest
npm.cmd run test:secondary -- -Dtest=TranscriptTest
```

These secondary tests do not load the model. Their saved console output is
`target/secondary/test-output.txt`, and JUnit reports are in `target/surefire-reports/`.

## Existing scripts and compatibility

All former script files are retained here. Root npm commands and launchers now
use `sugar_with_bro/`. `npm run test:all` retains the previous frontend lint/build
and CUDA backend tests; it is a separate command and was not run for this change.

Frontend configuration and the GPU workflow still refer to `scripts/`. To keep
those files untouched, this Windows workspace has a directory junction
`scripts -> sugar_with_bro`. It is an alias, not another copy of the scripts.
Directory junctions are local filesystem metadata and do not travel with a Git
checkout or archive. To recreate the alias in a checkout where `scripts` is absent:

```powershell
node sugar_with_bro/setup-script-alias.js
```

The setup command refuses to replace an existing real directory. Environments
that use the unchanged frontend/model commands must preserve or recreate this alias.
