#!/usr/bin/env python3
"""Offline recovery for the owner-approved LATCHI AES-256-GCM credential backup.
Requires Python 3.10+ and the cryptography package. No network use or code execution.
The recovery key MUST stay outside the Git repository.
"""
import argparse
import base64
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import stat
import struct
import sys
import zipfile
from cryptography.exceptions import InvalidTag
from cryptography.hazmat.primitives.ciphers.aead import AESGCM

MAGIC = b'LATCHI-VAULT-AES256GCM-V1\n'
MAX_VAULT = 64 * 1024 * 1024
MAX_HEADER = 64 * 1024

def safe_name(name):
    p = PurePosixPath(name)
    return bool(name) and not p.is_absolute() and '..' not in p.parts and '\\' not in name and '\n' not in name and '\r' not in name

def decrypt_bytes(vault_data, key_record):
    if len(vault_data) > MAX_VAULT or not vault_data.startswith(MAGIC):
        raise ValueError('Unsupported or oversized vault')
    start = len(MAGIC)
    if len(vault_data) < start + 4:
        raise ValueError('Truncated vault header')
    length = struct.unpack('>I', vault_data[start:start + 4])[0]
    if not 1 <= length <= MAX_HEADER:
        raise ValueError('Invalid vault header length')
    end = start + 4 + length
    if len(vault_data) < end + 16:
        raise ValueError('Truncated encrypted backup')
    try:
        header = json.loads(vault_data[start + 4:end])
        if header['format_version'] != 1 or header['cipher'] != 'AES-256-GCM':
            raise ValueError('Unsupported encryption format')
        if key_record['format'] != 'latchi-hub-recovery-key-v1' or key_record['vault_id'] != header['vault_id']:
            raise ValueError('This key does not belong to this vault')
        key = base64.b64decode(key_record['key_base64'], validate=True)
        nonce = base64.b64decode(header['nonce_base64'], validate=True)
    except (KeyError, TypeError, json.JSONDecodeError) as exc:
        raise ValueError('Invalid key record or vault header') from exc
    if len(key) != 32 or len(nonce) != 12:
        raise ValueError('Invalid AES-256-GCM key/nonce size')
    try:
        plain = AESGCM(key).decrypt(nonce, vault_data[end:], vault_data[:end])
    except InvalidTag as exc:
        raise ValueError('Wrong key or modified/corrupted vault; nothing restored') from exc
    if len(plain) > MAX_VAULT:
        raise ValueError('Oversized decrypted backup')
    return header, plain

def verified_entries(payload):
    with zipfile.ZipFile(io.BytesIO(payload)) as archive:
        names = archive.namelist()
        if len(names) != len(set(names)) or len(names) > 10000:
            raise ValueError('Duplicate or excessive backup entries')
        if any(not safe_name(n) for n in names):
            raise ValueError('Unsafe backup path')
        if sum(e.file_size for e in archive.infolist()) > MAX_VAULT:
            raise ValueError('Excessive expanded backup size')
        for e in archive.infolist():
            if e.is_dir() or stat.S_ISLNK((e.external_attr >> 16) & 0xffff):
                raise ValueError('Unexpected directory or symbolic link')
        manifest = json.loads(archive.read('BACKUP-MANIFEST.json'))
        expected = {e['archive_path']: e for e in manifest['files']}
        if set(names) != set(expected) | {'BACKUP-MANIFEST.json'}:
            raise ValueError('Backup file inventory mismatch')
        result = []
        for name, meta in sorted(expected.items()):
            data = archive.read(name)
            if len(data) != meta['bytes'] or hashlib.sha256(data).hexdigest() != meta['sha256']:
                raise ValueError('Backup integrity check failed')
            result.append((name, data))
        return manifest, result

def restore_entries(entries, destination):
    raw = Path(destination).expanduser()
    if raw.is_symlink():
        raise ValueError('Refusing a symbolic-link destination')
    out = raw.resolve()
    script_dir = Path(__file__).resolve().parent
    forbidden = []
    if script_dir.name == 'secure-backup':
        forbidden.append(script_dir.parent)
    for ancestor in [out, *out.parents, script_dir, *script_dir.parents]:
        if (ancestor / '.git').exists():
            forbidden.append(ancestor)
    if any(out == repo or out.is_relative_to(repo) for repo in forbidden):
        raise ValueError('Restore OUTSIDE every Git checkout to avoid committing plaintext credentials')
    if out.exists() and (not out.is_dir() or any(out.iterdir())):
        raise ValueError('Choose a new or empty output directory; existing files are never overwritten')
    old = os.umask(0o077)
    try:
        out.mkdir(parents=True, exist_ok=True, mode=0o700)
        out.chmod(0o700)
        for name, data in entries:
            if not safe_name(name):
                raise ValueError('Unsafe output path')
            p = out.joinpath(*PurePosixPath(name).parts)
            if not p.resolve().is_relative_to(out):
                raise ValueError('Output path escapes destination')
            p.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
            with p.open('xb') as f:
                f.write(data)
            p.chmod(0o600)
    finally:
        os.umask(old)
    return out

def main():
    parser = argparse.ArgumentParser(description='Offline, authenticated recovery of the LATCHI encrypted credential backup')
    parser.add_argument('--vault', required=True, type=Path)
    parser.add_argument('--key-file', required=True, type=Path)
    parser.add_argument('--output', type=Path, help='New/empty directory OUTSIDE any Git checkout')
    parser.add_argument('--verify-only', action='store_true', help='Authenticate and verify in memory; do not write plaintext')
    args = parser.parse_args()
    if not args.verify_only and args.output is None:
        parser.error('--output is required unless --verify-only is used')
    if args.key_file.stat().st_size > 8192 or args.vault.stat().st_size > MAX_VAULT:
        raise ValueError('Oversized input')
    record = json.loads(args.key_file.read_text(encoding='utf-8'))
    _, plain = decrypt_bytes(args.vault.read_bytes(), record)
    manifest, entries = verified_entries(plain)
    if args.verify_only:
        print('Authenticated encrypted backup; all', len(entries), 'files verified in memory. No plaintext written.')
    else:
        # The manifest contains the original-path mapping, but those paths are
        # never used as automatic write targets. Keep that map in the private
        # restored directory for the owner's manual review.
        restored = entries + [('BACKUP-MANIFEST.json', (json.dumps(manifest, ensure_ascii=False, indent=2) + '\n').encode('utf-8'))]
        out = restore_entries(restored, args.output)
        print('Restored and verified', len(entries), 'files plus the restore map outside Git:', out)
        print('No files were executed. Review the restore map before manually restoring operating credentials.')

if __name__ == '__main__':
    try:
        main()
    except Exception as exc:
        print('Recovery stopped:', str(exc), file=sys.stderr)
        sys.exit(1)
