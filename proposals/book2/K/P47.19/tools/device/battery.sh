#!/bin/sh
set -eu

if [ "$#" -ne 1 ] || [ "$1" != "--dry-run" ]; then
    printf '%s\n' 'usage: battery.sh --dry-run' >&2
    exit 2
fi

printf '%s\n' 'dry-run only | Floor | unplugged | fixed manual brightness | saver off'
printf '%s\n' 'record phone, brightness and distinct run ID per mode | planned budget, not yet measured'
for mode in standard lighter; do
    printf '%s\t%s\n' "$mode" 'verify mode, power and brightness'
    printf '%s\t%s\n' "$mode" 'reset battery statistics'
    for pass in 1 2; do
        printf '%s\tmini day 1\tpass %s\n' "$mode" "$pass"
    done
    printf '%s\t%s\n' "$mode" 'read app drain (uAh) and screen time (ms)'
    printf '%s\t%s\n' "$mode" 'verify uninterrupted conditions and report mAh per 30 min'
done
