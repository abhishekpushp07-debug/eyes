# Clip and opening film diagnostics

This draft covers 32 literal codes from P48.07, P48.10, P48.14 and P48.20.
Forwarded geometry results and computed codes remain outside this list.

| Code | What happened | What to do | Who |
| --- | --- | --- | --- |
| ASSET_CHECKSUM_MISMATCH | A clip differs from its recorded source. | Check the approved export and its recorded header digest. | Builder |
| ASSET_CLIP_DURATION | The frame count and duration disagree or exceed the limit. | Trim the clip and export it again. | Builder |
| ASSET_CLIP_HEADER | The video header is unreadable or too large. | Export a supported H.264 file and check its header. | Builder |
| ASSET_CLIP_KEYFRAMES | The clip lacks usable seek points. | Start with a keyframe and add one at least every half second. | Builder |
| ASSET_CLIP_RATE | The frame rate is unsupported. | Export at a constant whole number of frames per second. | Builder |
| ASSET_CLIP_SIZE | The short side has the wrong size. | Match the short side to the requested export size. | Builder |
| ASSET_CLIP_SIZES | The set of clip sizes is wrong. | Supply exactly the sizes required for this clip type. | Builder |
| ASSET_CLIP_SIZES_DISAGREE | The exports have different timelines. | Use the same frame rate and frame count for every size. | Builder |
| ASSET_PROVENANCE_INVALID | The creator or licence is missing. | Record both the creator and the licence. | Builder |
| ASSET_PROVENANCE_MISSING | The clip has no source record. | Add the approved source record before release. | Builder |
| BIND_CLIP | The clip reference is incomplete. | Check the clip identifier and required fields. | Builder |
| BIND_CLIP_REGION | A region is inconsistent. | Use unique region names and matching shapes across samples. | Builder |
| BIND_CLIP_REGION_TINY | A visible region is too small to tap. | Enlarge it on the small export. | Builder |
| BIND_CLIP_SIZE | The clip sizes fail validation. | Check both exports against the required dimensions and timeline. | Builder |
| BIND_CLIP_TIME | A clip time is invalid. | Check the duration and place samples in order inside the clip. | Builder |
| BIND_TIME_EDGE | The answer is on the first or last frame. | Choose a moment inside the clip. | Builder |
| BIND_TIME_INVISIBLE | The region is hidden during the answer. | Check its name and pick a visible interval. | Builder |
| BIND_TIME_NO_STILL | No still shows the accepted time. | Move the answer or widen the margin to include a still. | Builder |
| BIND_TIME_OUTSIDE | An answer time or margin is invalid. | Use decimal seconds within the clip duration. | Builder |
| BIND_TIME_TOO_SHORT | The interval or margin is too short. | Allow one second per interval and half a second per margin. | Builder |
| BIND_TIME_TOUCH | One answer can match two options. | Separate their accepted times, including margins. | Builder |
| CLIP_CONSENT_MISSING | A recognisable person has no consent record. | Supply the approved reference or replace the clip. | Builder |
| CLIP_GENERATED_INVALID | The generated clip fails source checks. | Verify that nobody is real and record the tool and model. | Builder |
| CLIP_SEEN_MISSING | The clip lacks a visual description. | Describe what is visible and time it to the clip. | Writer |
| CLIP_TEXT_KEY | A clip line lacks a unique text key. | Give every line a distinct nonempty key. | Builder |
| CLIP_WORDS_FORMAT | A caption row is malformed. | Check its millisecond timestamp, speaker or sound label and text. | Writer |
| CLIP_WORDS_MISSING | The clip lacks its transcript. | Add the spoken lines and sounds with their times. | Writer |
| CLIP_WORDS_ORDER | Caption times repeat or go backwards. | Put the rows in order with a later time on each row. | Writer |
| FILM_INVALID | The opening film entry or asset is invalid. | Use one title film with unique asset, words and seen keys. | Builder |
| FILM_IS_NOT_EVIDENCE | A story item depends on the opening film. | Remove all story references to the film and its tracks. | Builder |
| FILM_TOO_LARGE | The opening film exceeds its byte budget. | Export a file of at most 12,000,000 bytes. | Builder |
| FILM_TOO_LONG | The opening film runs too long. | Trim the film to at most 120 seconds. | Builder |
