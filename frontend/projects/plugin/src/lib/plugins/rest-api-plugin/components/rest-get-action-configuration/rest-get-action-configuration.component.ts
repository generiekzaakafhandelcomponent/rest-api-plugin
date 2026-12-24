/*
 * Copyright 2026 Ritense BV, the Netherlands.
 *
 * Licensed under EUPL, Version 1.2 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import {Component, EventEmitter, Input, OnDestroy, OnInit, Output} from "@angular/core";
import {FunctionConfigurationComponent} from "@valtimo/plugin";
import {EditorModel} from "@valtimo/components";
import {BehaviorSubject, combineLatest, Observable, Subscription, take} from "rxjs";
import {RestGetActionConfig} from "../../models";

@Component({
  standalone: false,
  selector: "valtimo-rest-get-action-configuration",
  templateUrl: "./rest-get-action-configuration.component.html",
})
export class RestGetActionConfigurationComponent implements FunctionConfigurationComponent, OnInit, OnDestroy {
  @Input() save$!: Observable<void>;
  @Input() disabled$!: Observable<boolean>;
  @Input() pluginId!: string;
  @Input() prefillConfiguration$!: Observable<RestGetActionConfig>;
  @Output() valid: EventEmitter<boolean> = new EventEmitter<boolean>();
  @Output() configuration: EventEmitter<RestGetActionConfig> = new EventEmitter<RestGetActionConfig>();

  readonly queryParametersModel$ = new BehaviorSubject<EditorModel>({value: "", language: "json"});
  readonly path$ = new BehaviorSubject<string>("");
  readonly resultProcessVariableName$ = new BehaviorSubject<string>("");
  readonly handledStatusCodes$ = new BehaviorSubject<string>("");
  readonly bpmnErrors$ = new BehaviorSubject<string>("");

  private readonly queryParameters$ = new BehaviorSubject<string>("");
  private readonly valid$ = new BehaviorSubject<boolean>(false);
  private saveSubscription!: Subscription;
  private prefillSubscription!: Subscription;

  ngOnInit(): void {
    this.prefillSubscription = this.prefillConfiguration$?.pipe(take(1)).subscribe(config => {
      if (config) {
        this.path$.next(config.path ?? "");
        this.queryParameters$.next(config.queryParameters ?? "");
        this.resultProcessVariableName$.next(config.resultProcessVariableName ?? "");
        this.handledStatusCodes$.next(config.handledStatusCodes ?? "");
        this.bpmnErrors$.next(config.bpmnErrors ?? "");
        this.queryParametersModel$.next({value: config.queryParameters ?? "", language: "json"});
      }
      this.emitValid();
    });

    this.saveSubscription = this.save$?.subscribe(() => {
      combineLatest([this.path$, this.queryParameters$, this.resultProcessVariableName$, this.handledStatusCodes$, this.bpmnErrors$, this.valid$])
        .pipe(take(1))
        .subscribe(([path, queryParameters, resultProcessVariableName, handledStatusCodes, bpmnErrors, valid]) => {
          if (valid) {
            this.configuration.emit({
              path,
              queryParameters: queryParameters || undefined,
              resultProcessVariableName,
              handledStatusCodes: handledStatusCodes.trim() || undefined,
              bpmnErrors: bpmnErrors.trim() || undefined,
            });
          }
        });
    });
  }

  ngOnDestroy(): void {
    this.saveSubscription?.unsubscribe();
    this.prefillSubscription?.unsubscribe();
  }

  onPathChange(value: string): void {
    this.path$.next(value);
    this.emitValid();
  }

  onQueryParametersChange(value: string): void {
    this.queryParameters$.next(value);
  }

  onResultVariableChange(value: string): void {
    this.resultProcessVariableName$.next(value);
    this.emitValid();
  }

  onHandledStatusCodesChange(value: string): void {
    this.handledStatusCodes$.next(value);
    this.emitValid();
  }

  onBpmnErrorsChange(value: string): void {
    this.bpmnErrors$.next(value);
    this.emitValid();
  }

  private emitValid(): void {
    const valid = !!(
      this.path$.value?.trim() &&
      this.resultProcessVariableName$.value?.trim() &&
      /^\s*(\d{3}\s*(,\s*\d{3}\s*)*)?$/.test(this.handledStatusCodes$.value ?? "") &&
      (this.bpmnErrors$.value ?? "").split(",").every(entry => /^\s*([45](\d\d|xx)\s*=\s*[^\s=]+\s*)?$/.test(entry))
    );
    this.valid$.next(valid);
    this.valid.emit(valid);
  }
}
